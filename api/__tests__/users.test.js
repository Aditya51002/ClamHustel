const request = require('supertest');
const app = require('../src/app');
const dbHelper = require('../tests/helpers/db');
const User = require('../src/modules/users/user.model');
const RefreshToken = require('../src/modules/auth/refreshToken.model');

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

describe('Users Module', () => {
  let accessToken;

  beforeEach(async () => {
    const res = await request(app).post('/api/v1/auth/register').send({
      name: 'User Test',
      email: 'user@test.com',
      password: 'password123'
    });
    accessToken = res.body.accessToken;
  });

  describe('GET /api/v1/users/me', () => {
    it('should get current user profile without passwordHash', async () => {
      const res = await request(app)
        .get('/api/v1/users/me')
        .set('Authorization', `Bearer ${accessToken}`);

      expect(res.statusCode).toBe(200);
      expect(res.body.user).toHaveProperty('email', 'user@test.com');
      expect(res.body.user).not.toHaveProperty('passwordHash');
    });

    it('should fail without token', async () => {
      const res = await request(app).get('/api/v1/users/me');
      expect(res.statusCode).toBe(401);
    });
  });

  describe('PATCH /api/v1/users/me', () => {
    it('should update user fields', async () => {
      const res = await request(app)
        .patch('/api/v1/users/me')
        .set('Authorization', `Bearer ${accessToken}`)
        .send({ timezone: 'Europe/London' });

      expect(res.statusCode).toBe(200);
      expect(res.body.user).toHaveProperty('timezone', 'Europe/London');
    });
  });

  describe('DELETE /api/v1/users/me', () => {
    it('should delete the user and their registered data', async () => {
      const res = await request(app)
        .delete('/api/v1/users/me')
        .set('Authorization', `Bearer ${accessToken}`);

      expect(res.statusCode).toBe(204);

      // Verify user is gone
      const users = await User.find({});
      expect(users.length).toBe(0);

      // Verify refresh tokens are gone (deletionRegistry test)
      const tokens = await RefreshToken.find({});
      expect(tokens.length).toBe(0);
    });
  });
});
