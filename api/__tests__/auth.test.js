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

describe('Auth Module', () => {
  const mockUser = {
    name: 'Test User',
    email: 'test@example.com',
    password: 'password123'
  };

  describe('POST /api/v1/auth/register', () => {
    it('should register a user and return tokens', async () => {
      const res = await request(app).post('/api/v1/auth/register').send(mockUser);
      expect(res.statusCode).toBe(201);
      expect(res.body).toHaveProperty('accessToken');
      expect(res.body).toHaveProperty('refreshToken');
      expect(res.body.user).toHaveProperty('name', mockUser.name);
      expect(res.body.user).not.toHaveProperty('passwordHash');
    });

    it('should fail if email is taken', async () => {
      await request(app).post('/api/v1/auth/register').send(mockUser);
      const res = await request(app).post('/api/v1/auth/register').send(mockUser);
      expect(res.statusCode).toBe(400);
    });
  });

  describe('POST /api/v1/auth/login', () => {
    beforeEach(async () => {
      await request(app).post('/api/v1/auth/register').send(mockUser);
    });

    it('should login and return tokens', async () => {
      const res = await request(app).post('/api/v1/auth/login').send({
        email: mockUser.email,
        password: mockUser.password
      });
      expect(res.statusCode).toBe(200);
      expect(res.body).toHaveProperty('accessToken');
    });

    it('should fail on bad password and lock after max attempts', async () => {
      const badCreds = { email: mockUser.email, password: 'wrongpassword' };

      // 5 failed attempts
      for (let i = 0; i < 5; i++) {
        const res = await request(app).post('/api/v1/auth/login').send(badCreds);
        expect(res.statusCode).toBe(401);
      }

      // 6th attempt should be locked (429)
      const resLocked = await request(app).post('/api/v1/auth/login').send(badCreds);
      expect(resLocked.statusCode).toBe(429);
      expect(resLocked.body.error.message).toMatch(/Account is locked/);
    });
  });

  describe('POST /api/v1/auth/refresh and logout', () => {
    let refreshToken;

    beforeEach(async () => {
      const res = await request(app).post('/api/v1/auth/register').send(mockUser);
      refreshToken = res.body.refreshToken;
    });

    it('should refresh token and rotate it', async () => {
      const res = await request(app).post('/api/v1/auth/refresh').send({ refreshToken });
      expect(res.statusCode).toBe(200);
      expect(res.body).toHaveProperty('accessToken');
      expect(res.body).toHaveProperty('refreshToken');
      expect(res.body.refreshToken).not.toBe(refreshToken);
    });

    it('should logout and revoke token', async () => {
      const res = await request(app).post('/api/v1/auth/logout').send({ refreshToken });
      expect(res.statusCode).toBe(204);

      // Try to refresh with revoked token
      const refreshRes = await request(app).post('/api/v1/auth/refresh').send({ refreshToken });
      expect(refreshRes.statusCode).toBe(401);
    });
  });
});
