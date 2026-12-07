jest.mock('../src/config', () => ({
  PORT: '3000',
  MONGO_URI: 'mongodb://localhost:27017/test',
  JWT_ACCESS_SECRET: 'test-access-secret-123',
  JWT_REFRESH_SECRET: 'test-refresh-secret-123',
  AI_SERVICE_URL: 'http://localhost:8000',
  AI_SERVICE_KEY: 'test-service-key-123',
  AI_TIMEOUT_MS: 70000,
  STUDY_SESSION_MISS_GRACE_MINUTES: 60
}));

const mongoose = require('mongoose');
const request = require('supertest');
const express = require('express');

jest.mock('../src/modules/schedules/studySession.model');
jest.mock('../src/modules/schedules/studyPlan.model');
jest.mock('../src/modules/subjects/subject.model');
jest.mock('../src/modules/tasks/task.model');
jest.mock('../src/modules/users/user.model');
jest.mock('../src/modules/learningProfile/learningProfile.model');
jest.mock('../src/modules/gamification/xp.model');
jest.mock('../src/modules/gamification/gamificationProfile.model');
jest.mock('../src/modules/gamification/streak.model');
jest.mock('../src/modules/gamification/userChallenge.model');
jest.mock('../src/modules/gamification/userAchievement.model');

const StudySession = require('../src/modules/schedules/studySession.model');
const StudyPlan = require('../src/modules/schedules/studyPlan.model');
const User = require('../src/modules/users/user.model');
const GamificationProfile = require('../src/modules/gamification/gamificationProfile.model');
const Streak = require('../src/modules/gamification/streak.model');
const UserChallenge = require('../src/modules/gamification/userChallenge.model');
const UserAchievement = require('../src/modules/gamification/userAchievement.model');

const scheduleService = require('../src/modules/schedules/schedule.service');
const scheduleRoutes = require('../src/modules/schedules/schedule.routes');
const gamificationService = require('../src/modules/gamification/gamification.service');
const gamificationRoutes = require('../src/modules/gamification/gamification.routes');

jest.mock('../src/middleware/auth', () => (req, _res, next) => {
  req.user = { id: '507f1f77bcf86cd799439011' };
  next();
});

describe('Smart Focus Continuity Backend & Level Unlocks', () => {
  const userId = '507f1f77bcf86cd799439011';

  beforeEach(() => {
    jest.clearAllMocks();
    User.findById.mockReturnValue({
      select: jest.fn().mockReturnValue({
        lean: jest.fn().mockResolvedValue({ timezone: 'UTC' })
      })
    });
  });

  describe('extendSession & upcoming shift fairness', () => {
    it('extends session, shifts overlapping scheduled session preserving duration & original schedule, and does not grant XP', async () => {
      const sessAId = new mongoose.Types.ObjectId().toHexString();
      const sessBId = new mongoose.Types.ObjectId().toHexString();
      const sessA = {
        _id: sessAId,
        userId,
        subjectId: new mongoose.Types.ObjectId().toHexString(),
        date: '2026-12-08',
        startMin: 14 * 60,
        durationMin: 60,
        status: 'IN_PROGRESS',
        timezone: 'UTC',
        done: false
      };
      const sessB = {
        _id: sessBId,
        userId,
        subjectId: new mongoose.Types.ObjectId().toHexString(),
        date: '2026-12-08',
        startMin: 15 * 60,
        durationMin: 60,
        status: 'SCHEDULED',
        timezone: 'UTC',
        done: false
      };

      StudySession.findOne.mockResolvedValue(sessA);
      StudySession.findOneAndUpdate
        .mockResolvedValueOnce({
          ...sessA,
          durationMin: 80,
          originalDate: '2026-12-08',
          originalStartMin: 14 * 60,
          originalDurationMin: 60,
          extensionMinutes: 20,
          extensionCount: 1,
          adjustmentReason: 'SESSION_EXTENDED',
          xpAwarded: false,
          xpEarned: 0
        })
        .mockResolvedValueOnce({
          ...sessB,
          startMin: 15 * 60 + 20,
          durationMin: 60,
          originalDate: '2026-12-08',
          originalStartMin: 15 * 60,
          originalDurationMin: 60,
          lateStartMinutes: 0,
          adjustmentReason: 'PREVIOUS_SESSION_EXTENDED',
          rescheduledCount: 1
        });
      StudySession.find.mockReturnValue({
        sort: jest.fn().mockResolvedValue([sessB])
      });

      const res = await scheduleService.extendSession(sessAId, userId, {
        extensionMin: 20,
        autoAdjustUpcoming: true,
        clientEventId: 'ext-evt-1'
      });

      expect(res.duplicate).toBe(false);
      expect(res.session.durationMin).toBe(80);
      expect(res.session.originalDurationMin).toBe(60);
      expect(res.session.xpAwarded).toBe(false);
      expect(res.shiftedSessions).toHaveLength(1);
      expect(res.shiftedSessions[0].startMin).toBe(15 * 60 + 20);
      expect(res.shiftedSessions[0].durationMin).toBe(60);
      expect(res.shiftedSessions[0].originalStartMin).toBe(15 * 60);
      expect(res.conflicts).toEqual([]);
    });

    it('reports conflicts instead of silently overwriting plan availability bounds', async () => {
      const sessAId = new mongoose.Types.ObjectId().toHexString();
      const planId = new mongoose.Types.ObjectId().toHexString();
      const sessA = {
        _id: sessAId,
        userId,
        planId,
        date: '2026-12-08', // Tuesday (weekday 2)
        startMin: 15 * 60,
        durationMin: 60,
        status: 'IN_PROGRESS',
        timezone: 'UTC'
      };
      const sessB = {
        _id: new mongoose.Types.ObjectId().toHexString(),
        userId,
        date: '2026-12-08',
        startMin: 16 * 60,
        durationMin: 60,
        status: 'SCHEDULED',
        timezone: 'UTC'
      };

      StudySession.findOne.mockResolvedValue(sessA);
      StudySession.findOneAndUpdate.mockResolvedValueOnce({ ...sessA, durationMin: 80 });
      StudyPlan.findOne.mockReturnValue({
        select: jest.fn().mockReturnValue({
          lean: jest.fn().mockResolvedValue({
            availability: [{ day: 2, startMin: 14 * 60, endMin: 17 * 60 }]
          })
        })
      });
      StudySession.find.mockReturnValue({
        sort: jest.fn().mockResolvedValue([sessB])
      });

      const res = await scheduleService.extendSession(sessAId, userId, { extensionMin: 20 });
      expect(res.shiftedSessions).toEqual([]);
      expect(res.conflicts).toHaveLength(1);
      expect(res.conflicts[0].reason).toMatch(/availability/i);
    });

    it('treats duplicate clientEventId idempotently', async () => {
      const sessAId = new mongoose.Types.ObjectId().toHexString();
      StudySession.findOne.mockResolvedValue({
        _id: sessAId,
        userId,
        date: '2026-12-08',
        startMin: 900,
        durationMin: 80,
        status: 'IN_PROGRESS',
        lastExtensionEventId: 'dup-id-1'
      });

      const res = await scheduleService.extendSession(sessAId, userId, {
        extensionMin: 20,
        clientEventId: 'dup-id-1'
      });
      expect(res.duplicate).toBe(true);
      expect(StudySession.findOneAndUpdate).not.toHaveBeenCalled();
    });

    it('serves POST /api/v1/schedules/:id/extend over Express route', async () => {
      const app = express();
      app.use(express.json());
      app.use('/api/v1/schedules', scheduleRoutes);

      const sessAId = new mongoose.Types.ObjectId().toHexString();
      StudySession.findOne.mockResolvedValue({
        _id: sessAId,
        userId,
        date: '2026-12-08',
        startMin: 840,
        durationMin: 60,
        status: 'IN_PROGRESS'
      });
      StudySession.findOneAndUpdate.mockResolvedValue({
        _id: sessAId,
        userId,
        date: '2026-12-08',
        startMin: 840,
        durationMin: 80,
        status: 'IN_PROGRESS'
      });
      StudySession.find.mockReturnValue({
        sort: jest.fn().mockResolvedValue([])
      });

      const response = await request(app)
        .post(`/api/v1/schedules/${sessAId}/extend`)
        .send({ extensionMin: 20, autoAdjustUpcoming: true, clientEventId: 'http-ext-1' });

      expect(response.status).toBe(200);
      expect(response.body.session.durationMin).toBe(80);
    });
  });

  describe('Level-based feature unlocks & HTTP endpoint', () => {
    it('unlocks Smart Focus Continuity at level 10 while keeping permanent unlocks', async () => {
      // Total XP >= Level 10: compute exact threshold from curve base 100, exp 1.5
      // Lv1..Lv9 cumulative ~ 100 + 283 + 520 + 800 + 1118 + 1470 + 1852 + 2263 + 2700 = 11106 XP -> Lv10
      GamificationProfile.findOne.mockReturnValue({
        lean: jest.fn().mockResolvedValue({
          userId,
          totalXp: 11500,
          academicXp: 11000,
          wellbeingXp: 500,
          level: 10,
          unlockedFeatureIds: ['focus_identity', 'study_insights', 'custom_focus_presets', 'smart_focus_continuity']
        })
      });
      Streak.find.mockReturnValue({ lean: jest.fn().mockResolvedValue([]) });
      UserChallenge.find.mockReturnValue({ lean: jest.fn().mockResolvedValue([]) });
      UserAchievement.find.mockReturnValue({ lean: jest.fn().mockResolvedValue([]) });

      const app = express();
      app.use('/api/v1/gamification', gamificationRoutes);

      const res = await request(app).get('/api/v1/gamification/unlocks');
      expect(res.status).toBe(200);
      expect(res.body.level).toBe(10);
      const continuity = res.body.unlocks.find((u) => u.id === 'smart_focus_continuity');
      const advanced = res.body.unlocks.find((u) => u.id === 'advanced_planner');
      expect(continuity.unlocked).toBe(true);
      expect(advanced.unlocked).toBe(false);

      const profile = await gamificationService.getProfile(userId);
      expect(profile.unlockedFeatureIds).toContain('smart_focus_continuity');
    });
  });
});
