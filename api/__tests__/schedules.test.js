const request = require('supertest');
const app = require('../src/app');
const dbHelper = require('../tests/helpers/db');
const aiClient = require('../src/modules/ai/aiClient');

jest.mock('../src/config', () => ({
  PORT: '3000',
  MONGO_URI: 'mongodb://localhost:27017/test',
  JWT_ACCESS_SECRET: 'testsecret1234567890',
  JWT_REFRESH_SECRET: 'testsecret1234567890',
  JWT_ACCESS_TTL: '15m',
  CORS_ORIGINS: '*',
  AI_SERVICE_URL: 'http://localhost:8000',
  AI_SERVICE_KEY: 'testsecret1234567890',
  PASSWORD_MIN_LENGTH: 8,
  LOGIN_MAX_FAILED_ATTEMPTS: 5,
  LOGIN_LOCK_MINUTES: 15,
  BCRYPT_SALT_ROUNDS: 10,
  SUPPORT_CACHE_TTL_MS: 86400000
}));

jest.mock('../src/modules/ai/aiClient', () => ({
  generatePlanner: jest.fn(),
  chat: jest.fn(),
  generateQuiz: jest.fn(),
  getInsights: jest.fn(),
  analyzeJournal: jest.fn()
}));

const futureDate = (daysAhead) => {
  const dt = new Date();
  dt.setUTCDate(dt.getUTCDate() + daysAhead);
  return dt.toISOString().slice(0, 10);
};

const weekdayOf = (isoDate) => new Date(`${isoDate}T00:00:00Z`).getUTCDay();

beforeAll(async () => await dbHelper.connect());
afterEach(async () => {
  jest.clearAllMocks();
  await dbHelper.clearDatabase();
});
afterAll(async () => await dbHelper.closeDatabase());

describe('Schedules & Study Plan Lifecycle', () => {
  let accessToken;
  let otherToken;
  let subjectId;
  let otherSubjectId;
  let taskId;
  let otherTaskId;

  beforeEach(async () => {
    const authRes = await request(app).post('/api/v1/auth/register').send({
      name: 'Schedule User',
      email: 'sched@test.com',
      password: 'password123'
    });
    accessToken = authRes.body.accessToken;

    const otherAuth = await request(app).post('/api/v1/auth/register').send({
      name: 'Other User',
      email: 'other@test.com',
      password: 'password123'
    });
    otherToken = otherAuth.body.accessToken;

    const subjRes = await request(app)
      .post('/api/v1/subjects')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ name: 'Physics', color: '#ff0000', difficulty: 4 });
    subjectId = subjRes.body._id;

    const otherSubjRes = await request(app)
      .post('/api/v1/subjects')
      .set('Authorization', `Bearer ${otherToken}`)
      .send({ name: 'Chemistry', color: '#00ff00', difficulty: 3 });
    otherSubjectId = otherSubjRes.body._id;

    const taskRes = await request(app)
      .post('/api/v1/tasks')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ title: 'Kinematics worksheet', subjectId, priority: 'high', estimatedMin: 45 });
    taskId = taskRes.body._id;

    const otherTaskRes = await request(app)
      .post('/api/v1/tasks')
      .set('Authorization', `Bearer ${otherToken}`)
      .send({ title: 'Other task', subjectId: otherSubjectId, priority: 'low', estimatedMin: 30 });
    otherTaskId = otherTaskRes.body._id;
  });

  it('should create and retrieve manual study session', async () => {
    const day = futureDate(2);
    const createRes = await request(app)
      .post('/api/v1/schedules')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        subjectId,
        date: day,
        startMin: 600,
        durationMin: 45,
        goal: 'Chapter 1'
      });

    expect(createRes.statusCode).toBe(201);
    expect(createRes.body).toHaveProperty('goal', 'Chapter 1');

    const getRes = await request(app)
      .get(`/api/v1/schedules?from=${day}&to=${day}`)
      .set('Authorization', `Bearer ${accessToken}`);

    expect(getRes.statusCode).toBe(200);
    expect(getRes.body.sessions.length).toBe(1);
  });

  it('creates DRAFT plan without modifying active timetable, then atomically accepts and prevents duplicate accept', async () => {
    const d1 = futureDate(1);
    const d2 = futureDate(2);
    aiClient.generatePlanner.mockResolvedValue({
      title: 'Physics Sprint',
      summary: 'Focused revision across two days.',
      warnings: [],
      sessions: [
        { subjectId, taskId, title: 'Kinematics Focus', date: d1, startMin: 1020, durationMin: 60, goal: 'Solve worksheet', priority: 'high' },
        { subjectId, title: 'Waves Review', date: d2, startMin: 1020, durationMin: 45, goal: 'Review formulas', priority: 'med' }
      ]
    });

    const genRes = await request(app)
      .post('/api/v1/schedules/generate')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        startDate: d1,
        horizonDays: 3,
        subjectIds: [subjectId],
        taskIds: [taskId],
        maxDailyMinutes: 120,
        availability: [
          { day: weekdayOf(d1), startMin: 1020, endMin: 1200 },
          { day: weekdayOf(d2), startMin: 1020, endMin: 1200 }
        ]
      });

    expect(genRes.statusCode).toBe(201);
    expect(genRes.body.plan.status).toBe('DRAFT');
    expect(genRes.body.plan.proposedSessions.length).toBe(2);

    // Active timetable must still be empty before acceptance
    const beforeAccept = await request(app)
      .get(`/api/v1/schedules?from=${d1}&to=${d2}`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(beforeAccept.body.sessions.length).toBe(0);

    const planId = genRes.body.plan._id;
    const acceptRes = await request(app)
      .post(`/api/v1/schedules/plans/${planId}/accept`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({});

    expect(acceptRes.statusCode).toBe(201);
    expect(acceptRes.body.plan.status).toBe('ACCEPTED');
    expect(acceptRes.body.sessions.length).toBe(2);
    expect(acceptRes.body.sessions[0].planId).toBe(planId);
    expect(acceptRes.body.sessions[0].source).toBe('ai');

    // Duplicate acceptance must be rejected cleanly
    const dupRes = await request(app)
      .post(`/api/v1/schedules/plans/${planId}/accept`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({});
    expect(dupRes.statusCode).toBe(409);
    expect(dupRes.body.error.code).toBe('DUPLICATE_ACCEPTANCE');

    // Regenerating with parentPlanId creates v2 DRAFT without overwriting ACCEPTED plan
    const regenRes = await request(app)
      .post('/api/v1/schedules/generate')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        startDate: d1,
        horizonDays: 3,
        subjectIds: [subjectId],
        parentPlanId: planId,
        availability: [
          { day: weekdayOf(d1), startMin: 1020, endMin: 1200 },
          { day: weekdayOf(d2), startMin: 1020, endMin: 1200 }
        ]
      });
    if (regenRes.statusCode !== 201) require('fs').writeFileSync('regenRes.json', JSON.stringify(regenRes.body)); expect(regenRes.statusCode).toBe(201);
    expect(regenRes.body.plan.version).toBe(2);
    expect(regenRes.body.plan.status).toBe('DRAFT');

    const historyRes = await request(app)
      .get('/api/v1/schedules/plans')
      .set('Authorization', `Bearer ${accessToken}`);
    expect(historyRes.statusCode).toBe(200);
    expect(historyRes.body.plans.length).toBe(2);
  });

  it('rejects invalid or cross-user subjectId and taskId on generate', async () => {
    const d1 = futureDate(1);
    const badSubj = await request(app)
      .post('/api/v1/schedules/generate')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        startDate: d1,
        horizonDays: 2,
        subjectIds: [otherSubjectId],
        availability: [{ day: weekdayOf(d1), startMin: 540, endMin: 720 }]
      });
    expect(badSubj.statusCode).toBe(400);
    expect(badSubj.body.error.code).toBe('INVALID_SUBJECT_ID');

    const badTask = await request(app)
      .post('/api/v1/schedules/generate')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        startDate: d1,
        horizonDays: 2,
        subjectIds: [subjectId],
        taskIds: [otherTaskId],
        availability: [{ day: weekdayOf(d1), startMin: 540, endMin: 720 }]
      });
    expect(badTask.statusCode).toBe(400);
    expect(badTask.body.error.code).toBe('INVALID_TASK_ID');
  });

  it('rejects past session date, outside availability, daily limit violation, and overlapping sessions without partial insert', async () => {
    const d1 = futureDate(1);
    aiClient.generatePlanner.mockResolvedValue({
      sessions: [
        { subjectId, date: d1, startMin: 600, durationMin: 60, goal: 'Valid slot' }
      ]
    });

    const genRes = await request(app)
      .post('/api/v1/schedules/generate')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        startDate: d1,
        horizonDays: 2,
        subjectIds: [subjectId],
        maxDailyMinutes: 90,
        availability: [{ day: weekdayOf(d1), startMin: 540, endMin: 900 }]
      });
    const planId = genRes.body.plan._id;

    // Past date rejection on accept
    const pastRes = await request(app)
      .post(`/api/v1/schedules/plans/${planId}/accept`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        sessions: [{ subjectId, date: '2020-01-01', startMin: 600, durationMin: 60, goal: 'Past' }]
      });
    expect(pastRes.statusCode).toBe(409);

    // Outside availability rejection
    const outsideAvail = await request(app)
      .post(`/api/v1/schedules/plans/${planId}/accept`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        sessions: [{ subjectId, date: d1, startMin: 1200, durationMin: 60, goal: 'Late night' }]
      });
    expect(outsideAvail.statusCode).toBe(409);

    // Daily limit violation rejection
    const overLimit = await request(app)
      .post(`/api/v1/schedules/plans/${planId}/accept`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        sessions: [
          { subjectId, date: d1, startMin: 540, durationMin: 60, goal: 'S1' },
          { subjectId, date: d1, startMin: 660, durationMin: 60, goal: 'S2 exceeds 90' }
        ]
      });
    expect(overLimit.statusCode).toBe(409);

    // Overlap with existing manual session rejects entire plan atomically (no partial inserts)
    await request(app)
      .post('/api/v1/schedules')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ subjectId, date: d1, startMin: 600, durationMin: 60, goal: 'Manual lock' });

    const overlapRes = await request(app)
      .post(`/api/v1/schedules/plans/${planId}/accept`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        sessions: [
          { subjectId, date: d1, startMin: 540, durationMin: 45, goal: 'Non-conflicting 1' },
          { subjectId, date: d1, startMin: 615, durationMin: 45, goal: 'Overlapping 2' }
        ]
      });
    if (overlapRes.statusCode !== 409) require('fs').writeFileSync('overlapRes.json', JSON.stringify(overlapRes.body)); expect(overlapRes.statusCode).toBe(409);
    expect(overlapRes.body.error.code).toBe('SCHEDULE_CONFLICT');

    // Only the manual session exists; S1 was NOT partially inserted and draft stays DRAFT
    const sessionsAfter = await request(app)
      .get(`/api/v1/schedules?from=${d1}&to=${d1}`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(sessionsAfter.body.sessions.length).toBe(1);

    const draftCheck = await request(app)
      .get(`/api/v1/schedules/plans/${planId}`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(draftCheck.body.plan.status).toBe('DRAFT');
  });

  it('rejects draft cleanly and isolates cross-user plan access', async () => {
    const d1 = futureDate(1);
    aiClient.generatePlanner.mockResolvedValue({
      sessions: [{ subjectId, date: d1, startMin: 600, durationMin: 60, goal: 'Review' }]
    });

    const genRes = await request(app)
      .post('/api/v1/schedules/generate')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        startDate: d1,
        horizonDays: 2,
        subjectIds: [subjectId],
        availability: [{ day: weekdayOf(d1), startMin: 540, endMin: 900 }]
      });
    const planId = genRes.body.plan._id;

    // Cross-user access blocked
    const crossGet = await request(app)
      .get(`/api/v1/schedules/plans/${planId}`)
      .set('Authorization', `Bearer ${otherToken}`);
    expect(crossGet.statusCode).toBe(404);

    const crossReject = await request(app)
      .post(`/api/v1/schedules/plans/${planId}/reject`)
      .set('Authorization', `Bearer ${otherToken}`);
    expect(crossReject.statusCode).toBe(404);

    // Owner rejects draft
    const rejectRes = await request(app)
      .post(`/api/v1/schedules/plans/${planId}/reject`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(rejectRes.statusCode).toBe(200);
    expect(rejectRes.body.plan.status).toBe('REJECTED');

    // Zero sessions inserted
    const schedulesAfter = await request(app)
      .get(`/api/v1/schedules?from=${d1}&to=${d1}`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(schedulesAfter.body.sessions.length).toBe(0);
  });

  it('runs complete session lifecycle, XP ledger idempotency, miss & reschedule, and accountability summary', async () => {
    const d1 = futureDate(1);
    const d2 = futureDate(2);

    const createRes = await request(app)
      .post('/api/v1/schedules')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ subjectId, title: 'Mathematics', date: d1, startMin: 600, durationMin: 120, goal: 'Calculus' });
    expect(createRes.statusCode).toBe(201);
    expect(createRes.body.status).toBe('SCHEDULED');
    expect(createRes.body.potentialXp).toBe(20);
    const sessionId = createRes.body._id;

    // Cross-user lifecycle attempt rejected
    const crossStart = await request(app)
      .post(`/api/v1/schedules/${sessionId}/start`)
      .set('Authorization', `Bearer ${otherToken}`)
      .send({});
    expect(crossStart.statusCode).toBe(404);

    // Start -> Complete -> Idempotent Complete
    const startRes = await request(app)
      .post(`/api/v1/schedules/${sessionId}/start`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({});
    expect(startRes.statusCode).toBe(200);
    expect(startRes.body.session.status).toBe('IN_PROGRESS');

    const completeRes = await request(app)
      .post(`/api/v1/schedules/${sessionId}/complete`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({});
    expect(completeRes.statusCode).toBe(200);
    expect(completeRes.body.session.status).toBe('COMPLETED');
    expect(completeRes.body.xpEarned).toBe(20);
    expect(completeRes.body.xpAwarded).toBe(true);

    const repeatRes = await request(app)
      .post(`/api/v1/schedules/${sessionId}/complete`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({});
    expect(repeatRes.statusCode).toBe(200);
    expect(repeatRes.body.duplicate).toBe(true);

    const overviewRes = await request(app)
      .get('/api/v1/progress/overview?days=7')
      .set('Authorization', `Bearer ${accessToken}`);
    expect(overviewRes.statusCode).toBe(200);
    expect(overviewRes.body.xp).toBe(20);

    // Second session -> Miss -> Cannot complete -> Reschedule -> Scheduled again
    const s2Res = await request(app)
      .post('/api/v1/schedules')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ subjectId, title: 'Physics', date: d1, startMin: 800, durationMin: 60, goal: 'Mechanics' });
    const s2Id = s2Res.body._id;

    const missRes = await request(app)
      .post(`/api/v1/schedules/${s2Id}/miss`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(missRes.statusCode).toBe(200);
    expect(missRes.body.session.status).toBe('MISSED');
    expect(missRes.body.session.xpEarned).toBe(0);

    const completeMissed = await request(app)
      .post(`/api/v1/schedules/${s2Id}/complete`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({});
    expect(completeMissed.statusCode).toBe(409);

    const rescheduleRes = await request(app)
      .post(`/api/v1/schedules/${s2Id}/reschedule`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ date: d2, startMin: 600, durationMin: 60 });
    expect(rescheduleRes.statusCode).toBe(200);
    expect(rescheduleRes.body.session.status).toBe('SCHEDULED');
    expect(rescheduleRes.body.session.date).toBe(d2);

    const summaryRes = await request(app)
      .get(`/api/v1/schedules/accountability/today?date=${d1}`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(summaryRes.statusCode).toBe(200);
    expect(summaryRes.body.xpEarnedToday).toBe(20);
    expect(summaryRes.body.completedSessions).toHaveLength(1);
    expect(summaryRes.body.missedSessions).toHaveLength(0);
  });
});
