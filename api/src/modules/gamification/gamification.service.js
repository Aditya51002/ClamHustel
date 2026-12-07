const GamificationProfile = require('./gamificationProfile.model');
const XpLedger = require('./xp.model');
const Streak = require('./streak.model');
const xpService = require('./xp.service');
const streakService = require('./streak.service');
const achievementService = require('./achievement.service');
const challengeService = require('./challenge.service');
const config = require('./gamificationConfig');

const ensureProfile = async (userId) => {
  let profile = await GamificationProfile.findOne({ userId }).lean();
  if (!profile) {
    const doc = await xpService.recomputeProfile(userId);
    profile = doc?.toObject ? doc.toObject() : doc;
  }
  return profile || { userId, totalXp: 0, academicXp: 0, wellbeingXp: 0, level: 1, activityCounts: {} };
};

exports.getProfile = async (userId) => {
  const [profile, streaks, quests] = await Promise.all([
    ensureProfile(userId),
    Streak.find({ userId }).lean(),
    challengeService.getQuestsForUser(userId)
  ]);

  const achievements = await achievementService.getAchievementsForUser(userId, profile, streaks);
  const unlocked = achievements.filter((a) => a.unlocked);
  const levelInfo = xpService.levelFromXp(profile.totalXp || 0, config.levelCurve);
  const permanentUnlockSet = new Set(profile.unlockedFeatureIds || []);
  const featureUnlocks = (config.featureUnlocks || []).map((u) => ({
    id: u.id,
    level: u.level,
    title: u.title,
    description: u.description,
    unlocked: levelInfo.level >= u.level || permanentUnlockSet.has(u.id)
  }));

  return {
    level: levelInfo.level,
    totalXp: profile.totalXp || 0,
    academicXp: profile.academicXp || 0,
    wellbeingXp: profile.wellbeingXp || 0,
    xpIntoLevel: levelInfo.xpIntoLevel,
    xpForNext: levelInfo.xpForNext,
    progressPercent: levelInfo.progressPercent,
    streaks: streaks.map(streakService.formatStreak),
    activeQuestsCount: quests.filter((q) => !q.completed).length,
    completedQuestsCount: quests.filter((q) => q.completed).length,
    unlockedAchievementsCount: unlocked.length,
    totalAchievementsCount: achievements.length,
    recentAchievements: unlocked
      .sort((a, b) => String(b.unlockedAt || '').localeCompare(String(a.unlockedAt || '')))
      .slice(0, 3),
    featureUnlocks,
    unlockedFeatureIds: featureUnlocks.filter((u) => u.unlocked).map((u) => u.id)
  };
};

exports.getHistory = async (userId, { page = 1, limit = 20, category = null } = {}) => {
  const safePage = Math.max(1, Number(page) || 1);
  const safeLimit = Math.min(50, Math.max(1, Number(limit) || 20));
  const query = { userId };
  if (category && ['academic', 'wellbeing', 'general'].includes(category)) {
    query.category = category;
  }

  const [items, total] = await Promise.all([
    XpLedger.find(query)
      .sort({ createdAt: -1, _id: -1 })
      .skip((safePage - 1) * safeLimit)
      .limit(safeLimit)
      .lean(),
    XpLedger.countDocuments(query)
  ]);

  return {
    items: items.map((item) => ({
      id: String(item._id),
      eventType: item.eventType,
      sourceId: item.sourceId,
      amount: item.amount,
      category: item.category || xpService.resolveCategory(item.eventType),
      description: item.description || item.eventType,
      createdAt: item.createdAt ? new Date(item.createdAt).toISOString() : null
    })),
    page: safePage,
    limit: safeLimit,
    total,
    hasMore: safePage * safeLimit < total
  };
};

exports.getAchievements = async (userId) => {
  const [profile, streaks] = await Promise.all([
    ensureProfile(userId),
    Streak.find({ userId }).lean()
  ]);
  const achievements = await achievementService.getAchievementsForUser(userId, profile, streaks);
  return { achievements };
};

exports.getQuests = async (userId) => {
  const quests = await challengeService.getQuestsForUser(userId);
  return {
    quests,
    daily: quests.filter((q) => q.window === 'daily'),
    weekly: quests.filter((q) => q.window === 'weekly'),
    special: quests.filter((q) => q.window === 'special')
  };
};

exports.getStreaks = async (userId) => {
  const streaks = await Streak.find({ userId }).lean();
  return { streaks: streaks.map(streakService.formatStreak) };
};

exports.getUnlocks = async (userId) => {
  const profile = await ensureProfile(userId);
  const levelInfo = xpService.levelFromXp(profile.totalXp || 0, config.levelCurve);
  const permanentSet = new Set(profile.unlockedFeatureIds || []);
  const unlocks = (config.featureUnlocks || []).map((u) => ({
    id: u.id,
    level: u.level,
    title: u.title,
    description: u.description,
    unlocked: levelInfo.level >= u.level || permanentSet.has(u.id)
  }));
  return {
    level: levelInfo.level,
    unlocks
  };
};
