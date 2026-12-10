const UserAchievement = require('./userAchievement.model');
const Streak = require('./streak.model');
const config = require('./gamificationConfig');

exports.evaluateAchievements = async (userId, profile, streaks = null, dbSession = null) => {
  const definitions = config.achievements || [];
  if (definitions.length === 0) return [];

  const streakList = streaks || await (() => {
    const q = Streak.find({ userId }).lean();
    if (dbSession && typeof q.session === 'function') q.session(dbSession);
    return q;
  })();

  const maxStreak = streakList.reduce((max, s) => Math.max(max, s.longest || 0, s.current || 0), 0);
  const counts = profile?.activityCounts || {};
  const level = profile?.level || 1;

  const existingQuery = UserAchievement.find({ userId });
  if (dbSession && typeof existingQuery.session === 'function') existingQuery.session(dbSession);
  const existingDocs = await existingQuery;
  const existingMap = new Map(existingDocs.map((d) => [d.achievementId, d]));

  const newlyUnlocked = [];
  const now = new Date();

  for (const def of definitions) {
    let metricValue = 0;
    if (def.metric === 'LEVEL_REACHED') {
      metricValue = level;
    } else if (def.metric === 'STREAK_DAYS') {
      metricValue = maxStreak;
    } else {
      metricValue = Number(counts[def.metric] || 0);
    }

    const clampedProgress = Math.min(def.target, Math.max(0, metricValue));
    const shouldUnlock = clampedProgress >= def.target;
    const existing = existingMap.get(def.id);

    if (!existing) {
      if (clampedProgress === 0 && !shouldUnlock) continue;
      const unlockedAt = shouldUnlock ? now : null;
      try {
        if (dbSession) {
          await UserAchievement.create(
            [{ userId, achievementId: def.id, progress: clampedProgress, unlockedAt }],
            { session: dbSession }
          );
        } else {
          await UserAchievement.create({
            userId,
            achievementId: def.id,
            progress: clampedProgress,
            unlockedAt
          });
        }
        if (shouldUnlock) newlyUnlocked.push(def);
      } catch (err) {
        if (err.code !== 11000) throw err;
      }
      continue;
    }

    const becameUnlocked = shouldUnlock && !existing.unlockedAt;
    if (existing.progress !== clampedProgress || becameUnlocked) {
      existing.progress = Math.max(existing.progress || 0, clampedProgress);
      if (becameUnlocked) existing.unlockedAt = now;
      await existing.save(dbSession ? { session: dbSession } : undefined);
      if (becameUnlocked) newlyUnlocked.push(def);
    }
  }

  return newlyUnlocked;
};

exports.getAchievementsForUser = async (userId, profile = null, streaks = null) => {
  const definitions = config.achievements || [];
  const userDocs = await UserAchievement.find({ userId }).lean();
  const userMap = new Map(userDocs.map((d) => [d.achievementId, d]));
  const counts = profile?.activityCounts || {};
  const level = profile?.level || 1;
  const maxStreak = (streaks || []).reduce((max, s) => Math.max(max, s.longest || 0, s.current || 0), 0);

  return definitions.map((def) => {
    const doc = userMap.get(def.id);
    const liveProgress = def.metric === 'LEVEL_REACHED'
      ? level
      : def.metric === 'STREAK_DAYS'
        ? maxStreak
        : Number(counts[def.metric] || 0);
    const progress = Math.min(def.target, Math.max(doc?.progress || 0, liveProgress));
    const unlocked = Boolean(doc?.unlockedAt) || progress >= def.target;

    return {
      id: def.id,
      title: def.title,
      description: def.description,
      badgeName: def.badgeName,
      category: def.category,
      tier: def.tier,
      metric: def.metric,
      target: def.target,
      progress,
      unlocked,
      unlockedAt: doc?.unlockedAt ? new Date(doc.unlockedAt).toISOString() : null
    };
  });
};
