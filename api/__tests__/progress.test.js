const request = require('supertest');
const app = require('../src/app');
const dbHelper = require('../tests/helpers/db');
const Subject = require('../src/modules/subjects/subject.model');
const StudySession = require('../src/modules/schedules/studySession.model');
const UserChallenge = require('../src/modules/gamification/userChallenge.model');
const Quiz = require('../src/modules/quizzes/quiz.model');
const QuizAttempt = require('../src/modules/quizzes/quizAttempt.model');
const MoodEntry = require('../src/modules/mood/mood.model');
const FocusSession = require('../src/modules/focus/focusSession.model');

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

const isoDaysOffset = (deltaDays) => {
  const d = new Date();
  d.setUTCDate(d.getUTCDate() + deltaDays);
  return d.toISOString().slice(0, 10);
};

beforeAll(async () => await dbHelper.connect());
afterEach(async () => await dbHelper.clearDatabase());
afterAll(async () => await dbHelper.closeDatabase());

describe('Progress Aggregation & Overview API', () => {
  let accessToken;
  let userId;
  let mathSubjectId;

  beforeEach(async () => {
    const authRes = await request(app).post('/api/v1/auth/register').send({
      name: 'Analytics User',
      email: 'analytics@test.com',
      password: 'password123'
    });
    accessToken = authRes.body.accessToken;
    userId = authRes.body.user._id || authRes.body.user.id;

    const subject = await Subject.create({ userId, name: 'Mathematics', difficulty: 4 });
    mathSubjectId = subject._id;
  });

  it('counts only completed study sessions within requested window and excludes uncompleted/future sessions', async () => {
    const today = isoDaysOffset(0);
    const yesterday = isoDaysOffset(-1);
    const twoDaysAgo = isoDaysOffset(-2);
    const futureDay = isoDaysOffset(2);
    const twentyDaysAgo = isoDaysOffset(-20);

    await StudySession.create([
      { userId, subjectId: mathSubjectId, date: today, startMin: 600, durationMin: 45, done: true },
      { userId, subjectId: mathSubjectId, date: yesterday, startMin: 600, durationMin: 60, done: true },
      // Uncompleted session today must NOT count toward completed study minutes
      { userId, subjectId: mathSubjectId, date: today, startMin: 800, durationMin: 90, done: false },
      // Future session even if somehow flagged done must NOT count
      { userId, subjectId: mathSubjectId, date: futureDay, startMin: 600, durationMin: 120, done: true },
      // Session 20 days ago excluded in 7d window, included in 30d window
      { userId, subjectId: mathSubjectId, date: twentyDaysAgo, startMin: 600, durationMin: 50, done: true },
      { userId, subjectId: mathSubjectId, date: twoDaysAgo, startMin: 600, durationMin: 30, done: false }
    ]);

    const res7 = await request(app)
      .get('/api/v1/progress/overview?days=7')
      .set('Authorization', `Bearer ${accessToken}`);

    expect(res7.statusCode).toBe(200);
    expect(res7.body.days).toBe(7);
    expect(res7.body.totalCompletedStudyMinutes).toBe(105);
    expect(res7.body.completedStudySessions).toBe(2);
    expect(res7.body.scheduledStudySessions).toBe(4);
    expect(res7.body.weeklyStudyMinutes[0].totalMin).toBe(105);
    expect(res7.body.dailyStudyMinutes).toEqual([
      { date: yesterday, totalMin: 60, sessionCount: 1 },
      { date: today, totalMin: 45, sessionCount: 1 }
    ]);

    const res30 = await request(app)
      .get('/api/v1/progress/overview?days=30')
      .set('Authorization', `Bearer ${accessToken}`);
    expect(res30.statusCode).toBe(200);
    expect(res30.body.days).toBe(30);
    expect(res30.body.totalCompletedStudyMinutes).toBe(155);
    expect(res30.body.completedStudySessions).toBe(3);
  });

  it('enriches challenges from config and aggregates focus, quiz counts, and mood trends', async () => {
    await UserChallenge.create({
      userId,
      challengeId: 'study_3_days',
      progress: 2,
      periodStart: isoDaysOffset(-3)
    });

    const quiz = await Quiz.create({
      userId,
      subjectId: mathSubjectId,
      topic: 'Derivatives',
      difficulty: 3,
      questions: [{ text: 'Q1', options: ['A', 'B'], correctIndex: 0 }]
    });
    await QuizAttempt.create([
      { userId, quizId: quiz._id, answers: [0], score: 80, durationSec: 45 },
      { userId, quizId: quiz._id, answers: [0], score: 100, durationSec: 40 }
    ]);

    await MoodEntry.create([
      { userId, score: 3, tags: ['tired'], loggedAt: new Date(Date.now() - 2 * 86400000) },
      { userId, score: 5, tags: ['calm'], loggedAt: new Date() }
    ]);

    await FocusSession.create({
      userId,
      mode: 'pomodoro',
      plannedMin: 25,
      actualMin: 25,
      completed: true,
      startedAt: new Date()
    });

    const res = await request(app)
      .get('/api/v1/progress/overview')
      .set('Authorization', `Bearer ${accessToken}`);

    expect(res.statusCode).toBe(200);
    expect(res.body.quizAverage).toBe(90);
    expect(res.body.quizAttemptCount).toBe(2);
    expect(res.body.recentQuizScores.length).toBe(2);
    expect(res.body.moodAverage).toBe(4);
    expect(res.body.moodEntryCount).toBe(2);
    expect(res.body.moodTrend).toBe(2);
    expect(res.body.focusStats.totalMinutes).toBe(25);
    expect(res.body.focusStats.dailyMinutes[0]).toMatchObject({
      totalMin: 25,
      sessions: 1
    });
    expect(res.body.focusStats.dailyMinutes[0]).not.toHaveProperty('minutes');
    expect(res.body.activeChallenges[0]).toMatchObject({
      challengeId: 'study_3_days',
      title: 'Study 3 Days in a Week',
      target: 3,
      xpReward: 200,
      progress: 2
    });
  });
});
