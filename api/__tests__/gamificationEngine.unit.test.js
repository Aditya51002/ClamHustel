const mongoose = require('mongoose');
const request = require('supertest');
const express = require('express');

jest.mock('../src/modules/gamification/xp.model');
jest.mock('../src/modules/gamification/gamificationProfile.model');
jest.mock('../src/modules/gamification/gamificationEvent.model');
jest.mock('../src/modules/gamification/userAchievement.model');
jest.mock('../src/modules/gamification/userChallenge.model');
jest.mock('../src/modules/gamification/streak.model');
jest.mock('../src/modules/users/user.model');
jest.mock('../src/modules/wellness/wellnessExercise.model');

const XpLedger = require('../src/modules/gamification/xp.model');
const GamificationProfile = require('../src/modules/gamification/gamificationProfile.model');
const GamificationEvent = require('../src/modules/gamification/gamificationEvent.model');
const UserAchievement = require('../src/modules/gamification/userAchievement.model');
const UserChallenge = require('../src/modules/gamification/userChallenge.model');
const Streak = require('../src/modules/gamification/streak.model');
const User = require('../src/modules/users/user.model');
const WellnessExercise = require('../src/modules/wellness/wellnessExercise.model');

const xpService = require('../src/modules/gamification/xp.service');
const streakService = require('../src/modules/gamification/streak.service');
const challengeService = require('../src/modules/gamification/challenge.service');
const achievementService = require('../src/modules/gamification/achievement.service');
const eventProcessor = require('../src/modules/gamification/eventProcessor.service');
const wellnessService = require('../src/modules/wellness/wellness.service');
const gamificationService = require('../src/modules/gamification/gamification.service');
const gamificationRoutes = require('../src/modules/gamification/gamification.routes');
const config = require('../src/modules/gamification/gamificationConfig');

jest.mock('../src/middleware/auth', () => (req, _res, next) => {
  req.user = { id: '507f1f77bcf86cd799439011' };
  next();
});

describe('Gamification Engine & Wellbeing Safeguards Unit Tests', () => {
  const userId = '507f1f77bcf86cd799439011';

  beforeEach(() => {
    jest.clearAllMocks();
    User.findById.mockReturnValue({
      select: jest.fn().mockReturnValue({
        lean: jest.fn().mockResolvedValue({ timezone: 'Asia/Kolkata' })
      })
    });
  });

  describe('Wellbeing XP Safeguards & Rules', () => {
    it('awards identical XP regardless of mood score (no preference for positive mood)', () => {
      const lowMood = xpService.computeXp({ eventType: 'MOOD_LOGGED', score: 1 }, config.xpRules);
      const highMood = xpService.computeXp({ eventType: 'MOOD_LOGGED', score: 5 }, config.xpRules);
      expect(lowMood).toBe(10);
      expect(highMood).toBe(10);
    });

    it('awards fixed XP for journal entries regardless of sentiment or length', () => {
      const shortSad = xpService.computeXp(
        { eventType: 'JOURNAL_WRITTEN', body: 'tough day', sentiment: -0.9 },
        config.xpRules
      );
      const longHappy = xpService.computeXp(
        { eventType: 'JOURNAL_WRITTEN', body: 'x'.repeat(2000), sentiment: 0.9 },
        config.xpRules
      );
      expect(shortSad).toBe(15);
      expect(longHappy).toBe(15);
    });

    it('awards fixed XP for PSS-10 assessment regardless of stress score or band', () => {
      const lowStress = xpService.computeXp({ eventType: 'ASSESSMENT_COMPLETED', score: 4, band: 'low' }, config.xpRules);
      const highStress = xpService.computeXp({ eventType: 'ASSESSMENT_COMPLETED', score: 38, band: 'high' }, config.xpRules);
      expect(lowStress).toBe(15);
      expect(highStress).toBe(15);
    });

    it('awards 0 XP for interrupted or incomplete breathing and grounding sessions', () => {
      expect(xpService.computeXp({ eventType: 'BREATHING_COMPLETED', completed: false }, config.xpRules)).toBe(0);
      expect(xpService.computeXp({ eventType: 'GROUNDING_COMPLETED', completed: false }, config.xpRules)).toBe(0);
      expect(xpService.computeXp({ eventType: 'BREATHING_COMPLETED', completed: true }, config.xpRules)).toBe(10);
      expect(xpService.computeXp({ eventType: 'GROUNDING_COMPLETED', completed: true }, config.xpRules)).toBe(10);
    });

    it('computes quiz XP cleanly from correctCount and perfectBonus', () => {
      expect(xpService.computeXp({ eventType: 'QUIZ_SUBMITTED', correctCount: 4, score: 80 }, config.xpRules)).toBe(40);
      expect(xpService.computeXp({ eventType: 'QUIZ_SUBMITTED', correctCount: 5, score: 100 }, config.xpRules)).toBe(75);
    });
  });

  describe('Daily Cap & Duplicate Protection', () => {
    it('enforces dailyCap in user timezone and clamps remaining XP', async () => {
      XpLedger.find.mockResolvedValue([{ amount: 25 }]);
      XpLedger.create.mockResolvedValue({});

      const result = await xpService.awardXp(userId, 'MOOD_LOGGED', 'mood-3', { score: 2 });
      expect(result.awarded).toBe(true);
      expect(result.amount).toBe(5); // 30 dailyCap - 25 = 5 remaining
      expect(XpLedger.create).toHaveBeenCalledWith(
        expect.objectContaining({
          userId,
          eventType: 'MOOD_LOGGED',
          sourceId: 'mood-3',
          amount: 5,
          category: 'wellbeing'
        })
      );
    });

    it('treats duplicate unique index error (11000) idempotently', async () => {
      XpLedger.create.mockRejectedValue({ code: 11000 });
      const res = await xpService.awardXp(userId, 'TASK_COMPLETED', 'task-1', { priority: 'low' });
      expect(res.awarded).toBe(false);
      expect(res.duplicate).toBe(true);
    });
  });

  describe('Durable Event Processor Lifecycle', () => {
    it('claims PENDING event, awards XP, updates profile/achievements, and marks COMPLETED', async () => {
      const eventDoc = {
        _id: 'evt-doc-1',
        eventId: `JOURNAL_WRITTEN:${userId}:j-1`,
        userId,
        eventType: 'JOURNAL_WRITTEN',
        sourceId: 'j-1',
        payload: { journalId: 'j-1' },
        status: 'PENDING',
        attempts: 0,
        maxAttempts: 5
      };

      GamificationEvent.create.mockResolvedValue(eventDoc);
      GamificationEvent.findOneAndUpdate.mockResolvedValue({ ...eventDoc, attempts: 1, status: 'PROCESSING' });
      GamificationEvent.updateOne.mockResolvedValue({ modifiedCount: 1 });
      XpLedger.find.mockResolvedValue([]);
      XpLedger.create.mockResolvedValue({});
      UserChallenge.findOne.mockResolvedValue(null);
      UserChallenge.create.mockImplementation(async (doc) => ({ ...doc, save: jest.fn() }));
      XpLedger.aggregate.mockResolvedValue([{ _id: 'wellbeing', total: 15 }]);
      GamificationProfile.findOneAndUpdate.mockResolvedValue({
        userId,
        totalXp: 15,
        academicXp: 0,
        wellbeingXp: 15,
        level: 1,
        activityCounts: { JOURNAL_WRITTEN: 1 }
      });
      Streak.find.mockReturnValue({ lean: jest.fn().mockResolvedValue([]) });
      UserAchievement.find.mockResolvedValue([]);
      UserAchievement.create.mockResolvedValue({});

      const result = await eventProcessor.publishEvent(userId, 'JOURNAL_WRITTEN', 'j-1', { journalId: 'j-1' });
      expect(result.xpResult.awarded).toBe(true);
      expect(result.xpResult.amount).toBe(15);
      expect(GamificationEvent.updateOne).toHaveBeenCalledWith(
        { _id: 'evt-doc-1' },
        expect.objectContaining({
          $set: expect.objectContaining({ status: 'COMPLETED', lastError: null })
        })
      );
    });

    it('reverts failed event to PENDING under maxAttempts and allows retry', async () => {
      const failingDoc = {
        _id: 'evt-fail-1',
        eventId: `TASK_COMPLETED:${userId}:t-9`,
        userId,
        eventType: 'TASK_COMPLETED',
        sourceId: 't-9',
        payload: { skipXp: true },
        status: 'PENDING',
        attempts: 1,
        maxAttempts: 5
      };
      GamificationEvent.findOneAndUpdate.mockResolvedValue(failingDoc);
      UserChallenge.findOne.mockRejectedValueOnce(new Error('Transient DB error'));
      GamificationEvent.updateOne.mockResolvedValue({});

      await expect(eventProcessor.processEvent(failingDoc)).rejects.toThrow('Transient DB error');
      expect(GamificationEvent.updateOne).toHaveBeenCalledWith(
        { _id: 'evt-fail-1' },
        { $set: { status: 'PENDING', lastError: 'Transient DB error' } }
      );
    });
  });

  describe('Timezone-Aware Quests, Achievements & Streaks', () => {
    it('deduplicates same-day streaks and records history without XP penalty on gaps', () => {
      const day1 = streakService.nextStreak(null, '2026-12-01');
      expect(day1.current).toBe(1);
      const sameDay = streakService.nextStreak(day1, '2026-12-01');
      expect(sameDay.current).toBe(1);
      expect(sameDay.history[0].count).toBe(2);
      const gap = streakService.nextStreak({ current: 4, longest: 6, lastDate: '2026-12-01', history: [] }, '2026-12-05');
      expect(gap.current).toBe(1);
      expect(gap.longest).toBe(6);
    });

    it('evaluates and unlocks achievement tiers exactly once', async () => {
      const existingUnlocked = {
        achievementId: 'first_task',
        progress: 1,
        unlockedAt: new Date('2026-12-01T00:00:00Z'),
        save: jest.fn()
      };
      UserAchievement.find.mockResolvedValue([existingUnlocked]);
      UserAchievement.create.mockResolvedValue({});

      const unlocked = await achievementService.evaluateAchievements(
        userId,
        { level: 5, activityCounts: { TASK_COMPLETED: 10, FOCUS_COMPLETED: 1 } },
        [{ current: 7, longest: 7 }]
      );

      const unlockedIds = unlocked.map((a) => a.id);
      expect(unlockedIds).not.toContain('first_task');
      expect(unlockedIds).toContain('task_finisher');
      expect(unlockedIds).toContain('level_5');
      expect(unlockedIds).toContain('streak_7');
    });

    it('computes daily and weekly quest periods in user timezone', async () => {
      const lateUtcForIstNextDay = new Date('2026-12-07T20:00:00.000Z'); // 2026-12-08 01:30 IST
      const daily = challengeService.getPeriodBounds('daily', 'Asia/Kolkata', lateUtcForIstNextDay);
      expect(daily.periodStart).toBe('2026-12-08');
      const dailyUtc = challengeService.getPeriodBounds('daily', 'UTC', lateUtcForIstNextDay);
      expect(dailyUtc.periodStart).toBe('2026-12-07');
    });
  });

  describe('Wellness Exercise Completion & Gamification HTTP Endpoints', () => {
    it('does not award XP when breathing exercise is marked incomplete', async () => {
      WellnessExercise.create.mockResolvedValue({
        _id: new mongoose.Types.ObjectId(),
        type: 'breathing',
        completed: false,
        cyclesCompleted: 1,
        durationSec: 16
      });

      const res = await wellnessService.recordExercise(userId, {
        type: 'breathing',
        pattern: 'box',
        cyclesCompleted: 1,
        durationSec: 16,
        completed: false
      });
      expect(res.xpAwarded).toBe(0);
    });

    it('serves /profile, /history, /achievements, /quests, and /streaks over Express routes', async () => {
      const app = express();
      app.use(express.json());
      app.use('/api/v1/gamification', gamificationRoutes);

      GamificationProfile.findOne.mockReturnValue({
        lean: jest.fn().mockResolvedValue({
          userId,
          totalXp: 150,
          academicXp: 110,
          wellbeingXp: 40,
          level: 2,
          activityCounts: { TASK_COMPLETED: 2, MOOD_LOGGED: 3 }
        })
      });
      Streak.find.mockReturnValue({
        lean: jest.fn().mockResolvedValue([{ key: 'study', current: 2, longest: 4, lastDate: '2026-12-07', history: [] }])
      });
      UserChallenge.find.mockReturnValue({ lean: jest.fn().mockResolvedValue([]) });
      UserAchievement.find.mockReturnValue({ lean: jest.fn().mockResolvedValue([]) });
      XpLedger.find.mockReturnValue({
        sort: jest.fn().mockReturnValue({
          skip: jest.fn().mockReturnValue({
            limit: jest.fn().mockReturnValue({
              lean: jest.fn().mockResolvedValue([
                {
                  _id: 'xp-1',
                  eventType: 'TASK_COMPLETED',
                  sourceId: 't-1',
                  amount: 50,
                  category: 'academic',
                  description: 'Completed study task',
                  createdAt: new Date('2026-12-07T10:00:00Z')
                }
              ])
            })
          })
        })
      });
      XpLedger.countDocuments.mockResolvedValue(1);

      const profileRes = await request(app).get('/api/v1/gamification/profile');
      expect(profileRes.status).toBe(200);
      expect(profileRes.body.level).toBe(2);
      expect(profileRes.body.academicXp).toBe(110);
      expect(profileRes.body.wellbeingXp).toBe(40);

      const historyRes = await request(app).get('/api/v1/gamification/history?page=1&limit=10');
      expect(historyRes.status).toBe(200);
      expect(historyRes.body.items).toHaveLength(1);
      expect(historyRes.body.items[0].amount).toBe(50);

      const achievementsRes = await request(app).get('/api/v1/gamification/achievements');
      expect(achievementsRes.status).toBe(200);
      expect(achievementsRes.body.achievements.length).toBeGreaterThanOrEqual(10);

      const questsRes = await request(app).get('/api/v1/gamification/quests');
      expect(questsRes.status).toBe(200);
      expect(questsRes.body.daily.length).toBeGreaterThan(0);
      expect(questsRes.body.weekly.length).toBeGreaterThan(0);
      expect(questsRes.body.special.length).toBeGreaterThan(0);

      const streaksRes = await request(app).get('/api/v1/gamification/streaks');
      expect(streaksRes.status).toBe(200);
      expect(streaksRes.body.streaks).toHaveLength(1);
    });
  });
});
