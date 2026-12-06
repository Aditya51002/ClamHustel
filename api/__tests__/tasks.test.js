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

describe('Tasks Module', () => {
  let accessToken;

  beforeEach(async () => {
    const res = await request(app).post('/api/v1/auth/register').send({
      name: 'Task User', email: 'task@test.com', password: 'password123'
    });
    accessToken = res.body.accessToken;
  });

  it('should create and get tasks', async () => {
    const createRes = await request(app)
      .post('/api/v1/tasks')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({
        title: 'Study Math',
        priority: 'high',
        estimatedMin: 60
      });

    expect(createRes.statusCode).toBe(201);
    expect(createRes.body).toHaveProperty('title', 'Study Math');

    const getRes = await request(app)
      .get('/api/v1/tasks')
      .set('Authorization', `Bearer ${accessToken}`);

    expect(getRes.statusCode).toBe(200);
    expect(getRes.body.tasks.length).toBe(1);
    expect(getRes.body.tasks[0].title).toBe('Study Math');
  });
});
