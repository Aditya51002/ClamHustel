const UserChallenge = require('./userChallenge.model');
const config = require('./gamificationConfig');
const xpService = require('./xp.service');
const { getTodayInZone, getWeekStartInZone, addDaysIso } = require('../../utils/dateTime');

const getPeriodBounds = (windowType, timeZone = 'UTC', now = new Date()) => {
  if (windowType === 'daily') {
    const start = getTodayInZone(timeZone, now);
    return { periodStart: start, periodEnd: start };
  }
  if (windowType === 'special') {
    return { periodStart: 'special', periodEnd: null };
  }
  const start = getWeekStartInZone(timeZone, now);
  return { periodStart: start, periodEnd: addDaysIso(start, 6) };
};

const matchesChallengeEvent = (def, eventType) => {
  if (Array.isArray(def.eventTypes) && def.eventTypes.length > 0) {
    return def.eventTypes.includes(eventType);
  }
  return def.eventType === eventType;
};

exports.getPeriodBounds = getPeriodBounds;

exports.checkChallenges = async (userId, eventType, eventData = {}, dbSession = null) => {
  const timeZone = eventData.timezone || await xpService.getUserTimeZone(userId, dbSession);
  const now = eventData.now ? new Date(eventData.now) : new Date();
  const completedQuests = [];

  for (const def of config.challenges) {
    if (!matchesChallengeEvent(def, eventType)) continue;
    if ((eventType === 'BREATHING_COMPLETED' || eventType === 'GROUNDING_COMPLETED') && eventData.completed !== true) {
      continue;
    }

    const { periodStart } = getPeriodBounds(def.window, timeZone, now);
    const findQuery = UserChallenge.findOne({ userId, challengeId: def.id, periodStart });
    if (dbSession && typeof findQuery.session === 'function') findQuery.session(dbSession);
    let uc = await findQuery;

    if (!uc) {
      if (dbSession) {
        const [created] = await UserChallenge.create(
          [{ userId, challengeId: def.id, periodStart, progress: 0 }],
          { session: dbSession }
        );
        uc = created;
      } else {
        try {
          uc = await UserChallenge.create({ userId, challengeId: def.id, periodStart, progress: 0 });
        } catch (err) {
          if (err.code !== 11000) throw err;
          uc = await UserChallenge.findOne({ userId, challengeId: def.id, periodStart });
        }
      }
    }

    if (!uc.completedAt) {
      uc.progress = Math.min(def.target, (uc.progress || 0) + 1);
      if (uc.progress >= def.target) {
        uc.completedAt = now;
        await xpService.awardXp(
          userId,
          'CHALLENGE_COMPLETED',
          `${def.id}_${periodStart}`,
          {
            base: def.xpReward,
            category: def.category || 'general',
            description: `Completed quest: ${def.title}`,
            timezone: timeZone
          },
          dbSession
        );
        completedQuests.push({ id: def.id, title: def.title, window: def.window, xpReward: def.xpReward });
      }
      await uc.save(dbSession ? { session: dbSession } : undefined);
    }
  }

  return completedQuests;
};

exports.getQuestsForUser = async (userId) => {
  const timeZone = await xpService.getUserTimeZone(userId);
  const now = new Date();

  const boundsByWindow = {
    daily: getPeriodBounds('daily', timeZone, now),
    weekly: getPeriodBounds('weekly', timeZone, now),
    special: getPeriodBounds('special', timeZone, now)
  };

  const userRows = await UserChallenge.find({ userId }).lean();
  const rowMap = new Map(userRows.map((r) => [`${r.challengeId}:${r.periodStart}`, r]));

  return config.challenges.map((def) => {
    const bounds = boundsByWindow[def.window];
    const row = rowMap.get(`${def.id}:${bounds.periodStart}`);
    const progress = Math.min(def.target, row?.progress || 0);
    return {
      id: def.id,
      challengeId: def.id,
      title: def.title,
      description: def.description || '',
      window: def.window,
      category: def.category || 'general',
      optional: Boolean(def.optional),
      target: def.target,
      progress,
      xpReward: def.xpReward,
      periodStart: bounds.periodStart,
      periodEnd: bounds.periodEnd,
      completed: Boolean(row?.completedAt),
      completedAt: row?.completedAt ? new Date(row.completedAt).toISOString() : null
    };
  });
};
