const xpService = require('../src/modules/gamification/xp.service');
const streakService = require('../src/modules/gamification/streak.service');
const config = require('../src/modules/gamification/gamificationConfig');

describe('Gamification Logic Tests', () => {
  describe('XP Calculation', () => {
    it('should compute task completion XP based on priority multiplier', () => {
      const xp = xpService.computeXp({ eventType: 'TASK_COMPLETED', priority: 'high' }, config.xpRules);
      expect(xp).toBe(100); // 50 base * 2.0 multiplier
    });

    it('should compute pomodoro XP per minute', () => {
      const xp = xpService.computeXp({ eventType: 'POMODORO_COMPLETED', focusMin: 25 }, config.xpRules);
      expect(xp).toBe(50); // 25 min * 2 per minute
    });
  });

  describe('Level Curve', () => {
    it('should calculate level and remaining xp properly', () => {
      // curve base: 100, exponent: 1.5
      // Level 1 requirement: round(100 * 1^1.5) = 100
      // Level 2 requirement: round(100 * 2^1.5) ≈ 283
      const result = xpService.levelFromXp(150, config.levelCurve);
      expect(result.level).toBe(2);
      expect(result.xpIntoLevel).toBe(50); // 150 - 100
    });
  });

  describe('Streaks', () => {
    it('should handle same day as unchanged', () => {
      const prev = { current: 5, longest: 10, lastDate: '2026-06-01' };
      const next = streakService.nextStreak(prev, '2026-06-01');
      expect(next.current).toBe(5);
    });

    it('should increment on next day', () => {
      const prev = { current: 5, longest: 10, lastDate: '2026-06-01' };
      const next = streakService.nextStreak(prev, '2026-06-02');
      expect(next.current).toBe(6);
      expect(next.longest).toBe(10);
    });

    it('should reset on gap', () => {
      const prev = { current: 5, longest: 10, lastDate: '2026-06-01' };
      const next = streakService.nextStreak(prev, '2026-06-03');
      expect(next.current).toBe(1);
      expect(next.longest).toBe(10);
    });
  });
});
