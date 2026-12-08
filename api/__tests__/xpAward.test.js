const request = require('supertest');
const app = require('../src/app');
require('../src/events/listeners'); // loaded by server.js in production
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

describe('XP is awarded and shown in the profile', () => {
  let auth;

  beforeEach(async () => {
    const res = await request(app).post('/api/v1/auth/register').send({
      name: 'Xp User', email: 'xp@test.com', password: 'password123'
    });
    auth = { Authorization: `Bearer ${res.body.accessToken}` };
  });

  // Awards run in the background after the response, so wait for them to land.
  const waitForXp = async (minimum) => {
    let xp = 0;
    for (let i = 0; i < 50 && xp < minimum; i += 1) {
      await new Promise((resolve) => setTimeout(resolve, 100));
      xp = (await request(app).get('/api/v1/progress/overview').set(auth)).body.xp;
    }
    return xp;
  };

  it('awards XP for a finished task and a stress assessment', async () => {
    const task = await request(app).post('/api/v1/tasks').set(auth).send({ title: 'Read', priority: 'med' });
    await request(app).patch(`/api/v1/tasks/${task.body._id}`).set(auth).send({ status: 'done' }).expect(200);
    // 75 for a medium task plus 25 for the daily "complete a task" quest
    expect(await waitForXp(100)).toBe(100);

    await request(app).post('/api/v1/stress/assessment').set(auth).send({ answers: Array(10).fill(1) }).expect(201);
    expect(await waitForXp(115)).toBe(115);

    const profile = await request(app).get('/api/v1/gamification/profile').set(auth).expect(200);
    expect(profile.body.totalXp).toBe(115);
  });
});
