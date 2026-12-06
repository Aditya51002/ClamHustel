const request = require('supertest');
const app = require('../../src/app');
const dbHelper = require('../../tests/helpers/db');
const MoodEntry = require('../../src/modules/mood/mood.model');

// Mock config
jest.mock('../../src/config', () => ({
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
  MOOD_TAGS: ['Happy', 'Sad'],
  BCRYPT_SALT_ROUNDS: 10,
  SUPPORT_CACHE_TTL_MS: 86400000
}));

beforeAll(async () => await dbHelper.connect());
afterEach(async () => await dbHelper.clearDatabase());
afterAll(async () => await dbHelper.closeDatabase());

describe('Mood Module', () => {
  let accessToken;

  beforeEach(async () => {
    const res = await request(app).post('/api/v1/auth/register').send({
      name: 'Test', email: 'test@test.com', password: 'password123'
    });
    accessToken = res.body.accessToken;
  });

  it('should calculate summary properly', async () => {
    await MoodEntry.create([
      { userId: '60c72b2f9b1d8b001c8e4c8f', score: 3, tags: ['Happy'] },
      { userId: '60c72b2f9b1d8b001c8e4c8f', score: 5, tags: ['Happy', 'Focused'] },
    ]);
    
    // We can also test the service directly
    const moodService = require('../../src/modules/mood/mood.service');
    const summary = moodService.calculateSummary([
      { score: 3, tags: ['Happy'] },
      { score: 5, tags: ['Happy', 'Focused'] }
    ]);
    expect(summary.avg).toBe(4);
    expect(summary.topTags).toContain('Happy');
  });

  it('should post and get mood', async () => {
    const postRes = await request(app)
      .post('/api/v1/mood')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ score: 4, tags: ['Happy'], note: 'Good day' });
      
    expect(postRes.statusCode).toBe(201);
    
    const getRes = await request(app)
      .get('/api/v1/mood')
      .set('Authorization', `Bearer ${accessToken}`);
      
    expect(getRes.statusCode).toBe(200);
    expect(getRes.body.moods.length).toBe(1);
    expect(getRes.body.moods[0].score).toBe(4);
  });
});
