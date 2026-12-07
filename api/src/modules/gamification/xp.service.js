const mongoose = require('mongoose');
const XpLedger = require('./xp.model');
const GamificationProfile = require('./gamificationProfile.model');
const User = require('../users/user.model');
const config = require('./gamificationConfig');
const { getDayStartUtcInZone } = require('../../utils/dateTime');

const WELLBEING_EVENTS = new Set([
  'MOOD_LOGGED',
  'JOURNAL_WRITTEN',
  'BREATHING_COMPLETED',
  'GROUNDING_COMPLETED',
  'ASSESSMENT_COMPLETED'
]);

const DESCRIPTIONS = {
  TASK_COMPLETED: 'Completed study task',
  STUDY_SESSION_COMPLETED: 'Completed planned study session',
  POMODORO_COMPLETED: 'Completed Pomodoro session',
  QUIZ_SUBMITTED: 'Completed practice quiz',
  FOCUS_COMPLETED: 'Completed Focus session',
  FOCUS_BROKEN: 'Focus session ended early',
  DAILY_GOAL_MET: 'Reached daily study goal',
  MOOD_LOGGED: 'Logged mood check-in',
  JOURNAL_WRITTEN: 'Saved journal reflection',
  BREATHING_COMPLETED: 'Completed box breathing exercise',
  GROUNDING_COMPLETED: 'Completed grounding exercise',
  ASSESSMENT_COMPLETED: 'Completed stress self-assessment',
  CHALLENGE_COMPLETED: 'Completed quest'
};

exports.resolveCategory = (eventType, eventData = {}, rules = config.xpRules) => {
  if (eventData && ['academic', 'wellbeing', 'general'].includes(eventData.category)) {
    return eventData.category;
  }
  const rule = rules[eventType];
  if (rule && ['academic', 'wellbeing', 'general'].includes(rule.category)) {
    return rule.category;
  }
  return WELLBEING_EVENTS.has(eventType) ? 'wellbeing' : 'academic';
};

exports.computeXp = (event, rules = config.xpRules) => {
  if (!event || !event.eventType) return 0;

  // Quest/challenge reward path uses explicit base from config
  if (event.eventType === 'CHALLENGE_COMPLETED' || event.eventType === 'QUEST_COMPLETED') {
    const reward = Number(event.base ?? event.xpReward);
    return Number.isFinite(reward) && reward > 0 ? Math.round(reward) : 0;
  }

  const rule = rules[event.eventType];
  if (!rule) return 0;

  switch (event.eventType) {
    case 'TASK_COMPLETED': {
      const mult = (rule.priorityMultiplier && rule.priorityMultiplier[event.priority]) || 1;
      return Math.round((Number(rule.base) || 0) * mult);
    }
    case 'STUDY_SESSION_COMPLETED': {
      const intervals = Math.max(1, Number(rule.intervals) || 4);
      const scheduledDuration = Math.max(1, Number(event.scheduledDurationMin ?? event.durationMin) || 1);
      const lateStartMinutes = Math.max(0, Number(event.lateStartMinutes) || 0);
      const quarterDuration = scheduledDuration / intervals;
      const lateIntervals = Math.min(intervals, Math.floor(lateStartMinutes / quarterDuration));
      return Math.round(((Number(rule.base) || 0) * (intervals - lateIntervals)) / intervals);
    }
    case 'POMODORO_COMPLETED':
    case 'FOCUS_COMPLETED': {
      const mins = Math.max(0, Number(event.focusMin) || 0);
      const mult = event.strict ? (Number(rule.strictMultiplier) || 1) : 1;
      return Math.round(mins * (Number(rule.perMinute) || 0) * mult);
    }
    case 'QUIZ_SUBMITTED': {
      const correctCount = Math.max(0, Number(event.correctCount) || 0);
      let xp = correctCount * (Number(rule.perCorrect) || 0);
      if (Number(event.score) === 100) xp += (Number(rule.perfectBonus) || 0);
      return Math.round(xp);
    }
    case 'FOCUS_BROKEN': {
      const penalty = Math.max(0, Number(rule.penalty) || 0);
      return penalty > 0 ? -penalty : 0;
    }
    case 'DAILY_GOAL_MET':
      return Math.max(0, Math.round(Number(rule.base) || 0));
    case 'MOOD_LOGGED':
    case 'JOURNAL_WRITTEN':
    case 'ASSESSMENT_COMPLETED':
      // Wellbeing safeguard: fixed completion reward only, never scaled by mood score, sentiment, length, or stress band
      return Math.max(0, Math.round(Number(rule.base) || 0));
    case 'BREATHING_COMPLETED':
    case 'GROUNDING_COMPLETED':
      // Never award completion XP for interrupted or incomplete relaxation exercises
      if (event.completed !== true) return 0;
      return Math.max(0, Math.round(Number(rule.base) || 0));
    default:
      return 0;
  }
};

exports.levelFromXp = (rawTotal, curve = config.levelCurve) => {
  const safeTotal = Math.max(0, Number(rawTotal) || 0);
  let remaining = safeTotal;
  let level = 1;
  let xpRequiredForNext = Math.round(curve.base * Math.pow(level, curve.exponent));

  while (remaining >= xpRequiredForNext && xpRequiredForNext > 0) {
    remaining -= xpRequiredForNext;
    level++;
    xpRequiredForNext = Math.round(curve.base * Math.pow(level, curve.exponent));
  }

  return {
    level,
    xpIntoLevel: remaining,
    xpForNext: xpRequiredForNext,
    progressPercent: xpRequiredForNext > 0
      ? Math.min(100, Math.round((remaining / xpRequiredForNext) * 100))
      : 0
  };
};

exports.getUserTimeZone = async (userId, dbSession = null) => {
  if (typeof User.findById !== 'function') return 'UTC';
  const query = User.findById(userId).select('timezone').lean();
  if (dbSession && typeof query?.session === 'function') query.session(dbSession);
  const user = await query;
  return user?.timezone || 'UTC';
};

exports.recomputeProfile = async (userId, dbSession = null, incrementEventType = null) => {
  const userObjId = typeof userId === 'string' && mongoose.Types.ObjectId.isValid(userId)
    ? mongoose.Types.ObjectId.createFromHexString(userId)
    : userId;

  const aggPipeline = [
    { $match: { userId: userObjId } },
    {
      $group: {
        _id: '$category',
        total: { $sum: '$amount' }
      }
    }
  ];
  const agg = XpLedger.aggregate(aggPipeline);
  if (dbSession && typeof agg.session === 'function') agg.session(dbSession);
  const rows = await agg;

  let academicRaw = 0;
  let wellbeingRaw = 0;
  let generalRaw = 0;
  for (const r of rows) {
    if (r._id === 'wellbeing') wellbeingRaw += r.total || 0;
    else if (r._id === 'academic') academicRaw += r.total || 0;
    else generalRaw += r.total || 0;
  }

  const academicXp = Math.max(0, academicRaw);
  const wellbeingXp = Math.max(0, wellbeingRaw);
  const totalXp = Math.max(0, academicRaw + wellbeingRaw + generalRaw);
  const { level } = exports.levelFromXp(totalXp, config.levelCurve);

  const earnedFeatureIds = (config.featureUnlocks || [])
    .filter((u) => level >= u.level)
    .map((u) => u.id);

  const update = {
    $set: {
      totalXp,
      academicXp,
      wellbeingXp,
      level,
      updatedAt: new Date()
    }
  };
  if (earnedFeatureIds.length > 0) {
    update.$addToSet = { unlockedFeatureIds: { $each: earnedFeatureIds } };
  }
  if (incrementEventType) {
    update.$inc = { [`activityCounts.${incrementEventType}`]: 1 };
  }

  const opts = { upsert: true, new: true };
  if (dbSession) opts.session = dbSession;
  return GamificationProfile.findOneAndUpdate({ userId }, update, opts);
};

exports.awardXp = async (userId, eventType, sourceId, eventData = {}, dbSession = null) => {
  let amount = exports.computeXp({ eventType, ...eventData }, config.xpRules);
  if (amount === 0) return { awarded: false, amount: 0, duplicate: false };

  // Wellbeing safeguard: never deduct XP for wellbeing events
  const category = exports.resolveCategory(eventType, eventData, config.xpRules);
  if (category === 'wellbeing' && amount < 0) {
    return { awarded: false, amount: 0, duplicate: false };
  }

  const rule = config.xpRules[eventType];
  if (rule && rule.dailyCap && amount > 0) {
    const timeZone = eventData.timezone || await exports.getUserTimeZone(userId, dbSession);
    const startOfDay = getDayStartUtcInZone(timeZone, eventData.now ? new Date(eventData.now) : new Date());

    const query = XpLedger.find({
      userId,
      eventType,
      createdAt: { $gte: startOfDay }
    });
    if (dbSession && typeof query.session === 'function') query.session(dbSession);
    const todayEntries = await query;

    const todayTotal = todayEntries.reduce((acc, e) => acc + (e.amount || 0), 0);
    const remainingCap = rule.dailyCap - todayTotal;
    if (remainingCap <= 0) {
      return { awarded: false, amount: 0, duplicate: false, capped: true };
    }
    amount = Math.min(amount, remainingCap);
  }

  const payload = {
    userId,
    eventType,
    sourceId: String(sourceId),
    amount,
    category,
    eventId: eventData.eventId || `${eventType}:${userId}:${sourceId}`,
    description: eventData.description || DESCRIPTIONS[eventType] || eventType
  };

  try {
    if (dbSession) {
      await XpLedger.create([payload], { session: dbSession });
    } else {
      await XpLedger.create(payload);
    }
    return { awarded: true, amount, category, duplicate: false };
  } catch (err) {
    if (err.code !== 11000) throw err;
    return { awarded: false, amount, category, duplicate: true };
  }
};
