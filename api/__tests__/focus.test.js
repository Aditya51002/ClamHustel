const request = require('supertest');
const app = require('../src/app');
const dbHelper = require('../tests/helpers/db');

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

beforeAll(async () => await dbHelper.connect());
afterEach(async () => await dbHelper.clearDatabase());
afterAll(async () => await dbHelper.closeDatabase());

describe('Focus Module', () => {
  let accessToken;

  beforeEach(async () => {
    const authRes = await request(app).post('/api/v1/auth/register').send({
      name: 'Focus User', email: 'focus@test.com', password: 'password123'
    });
    accessToken = authRes.body.accessToken;
  });

  it('should start and end focus session', async () => {
    const startRes = await request(app)
      .post('/api/v1/focus/sessions')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        mode: 'normal',
        plannedMin: 25,
        startedAt: new Date().toISOString()
      });

    expect(startRes.statusCode).toBe(201);
    expect(startRes.body).toHaveProperty('_id');
    const sessionId = startRes.body._id;

    const endRes = await request(app)
      .patch(`/api/v1/focus/sessions/${sessionId}/end`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        completed: true,
        actualMin: 25
      });

    expect(endRes.statusCode).toBe(200);
    expect(endRes.body).toHaveProperty('completed', true);
    expect(endRes.body).toHaveProperty('status', 'completed');
  });

  it('should handle idempotent repeat completion and reject completed->broken flip', async () => {
    const startRes = await request(app)
      .post('/api/v1/focus/sessions')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        mode: 'strict',
        plannedMin: 25,
        startedAt: new Date(Date.now() - 25 * 60000).toISOString(),
        taskName: 'Physics'
      });
    const sessionId = startRes.body._id;

    const firstEnd = await request(app)
      .patch(`/api/v1/focus/sessions/${sessionId}/end`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ completed: true, actualMin: 120 });

    expect(firstEnd.statusCode).toBe(200);
    expect(firstEnd.body.actualMin).toBe(25);

    const repeatEnd = await request(app)
      .patch(`/api/v1/focus/sessions/${sessionId}/end`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ completed: true, actualMin: 25 });

    expect(repeatEnd.statusCode).toBe(200);
    expect(repeatEnd.body.status).toBe('completed');

    const flipAttempt = await request(app)
      .patch(`/api/v1/focus/sessions/${sessionId}/end`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ completed: false, actualMin: 5 });

    expect(flipAttempt.statusCode).toBe(409);
  });

  it('should reject distractions after session ends and return extended stats', async () => {
    const startRes = await request(app)
      .post('/api/v1/focus/sessions')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        mode: 'normal',
        plannedMin: 15,
        startedAt: new Date(Date.now() - 15 * 60000).toISOString()
      });
    const sessionId = startRes.body._id;

    const distractRes = await request(app)
      .post(`/api/v1/focus/sessions/${sessionId}/distractions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        attempts: [{ packageName: 'com.instagram.android', appLabel: 'Instagram', at: new Date().toISOString() }]
      });
    expect(distractRes.statusCode).toBe(201);

    await request(app)
      .patch(`/api/v1/focus/sessions/${sessionId}/end`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ completed: true, actualMin: 15 });

    const lateDistract = await request(app)
      .post(`/api/v1/focus/sessions/${sessionId}/distractions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        attempts: [{ packageName: 'com.instagram.android', appLabel: 'Instagram', at: new Date().toISOString() }]
      });
    expect(lateDistract.statusCode).toBe(409);

    const statsRes = await request(app)
      .get('/api/v1/focus/stats?days=7')
      .set('Authorization', `Bearer ${accessToken}`);
    expect(statsRes.statusCode).toBe(200);
    expect(statsRes.body).toHaveProperty('completedSessions', 1);
    expect(statsRes.body).toHaveProperty('totalDistractions', 1);
    expect(Array.isArray(statsRes.body.dailyMinutes)).toBe(true);
    expect(statsRes.body.dailyMinutes.length).toBe(1);
    expect(statsRes.body.dailyMinutes[0]).toMatchObject({
      totalMin: 15,
      sessions: 1
    });
    expect(statsRes.body.dailyMinutes[0]).toHaveProperty('date');
    expect(statsRes.body.dailyMinutes[0]).not.toHaveProperty('minutes');
  });
});
