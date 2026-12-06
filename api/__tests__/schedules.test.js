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

describe('Schedules Module', () => {
  let accessToken, subjectId;

  beforeEach(async () => {
    const authRes = await request(app).post('/api/v1/auth/register').send({
      name: 'Schedule User', email: 'sched@test.com', password: 'password123'
    });
    accessToken = authRes.body.accessToken;

    const subjRes = await request(app)
      .post('/api/v1/subjects')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ name: 'Physics', color: '#ff0000' });
    subjectId = subjRes.body._id;
  });

  it('should create and retrieve study session', async () => {
    const createRes = await request(app)
      .post('/api/v1/schedules')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        subjectId,
        date: '2026-06-01',
        startMin: 600,
        durationMin: 45,
        goal: 'Chapter 1'
      });

    expect(createRes.statusCode).toBe(201);
    expect(createRes.body).toHaveProperty('goal', 'Chapter 1');

    const getRes = await request(app)
      .get('/api/v1/schedules?from=2026-06-01&to=2026-06-01')
      .set('Authorization', `Bearer ${accessToken}`);

    expect(getRes.statusCode).toBe(200);
    expect(getRes.body.sessions.length).toBe(1);
  });
});
