const mongoose = require('mongoose');
const GamificationEvent = require('./gamificationEvent.model');
const config = require('./gamificationConfig');
const xpService = require('./xp.service');
const streakService = require('./streak.service');
const challengeService = require('./challenge.service');
const achievementService = require('./achievement.service');
const eventTypes = require('../../events/types');
const { getTodayInZone, supportsTransactions } = require('../../utils/dateTime');

const buildEventId = (userId, eventType, sourceId) => `${eventType}:${userId}:${sourceId}`;

const shouldCountActivity = (eventType, payload = {}) => {
  if (eventType === eventTypes.FOCUS_BROKEN) return false;
  if (eventType === eventTypes.TASK_COMPLETED && payload.skipXp) return false;
  if (
    (eventType === eventTypes.BREATHING_COMPLETED || eventType === eventTypes.GROUNDING_COMPLETED) &&
    payload.completed !== true
  ) {
    return false;
  }
  return true;
};

const runEventWork = async (eventDoc, dbSession = null) => {
  const { userId, eventType, sourceId, payload = {} } = eventDoc;
  const timeZone = payload.timezone || await xpService.getUserTimeZone(userId, dbSession);
  const now = payload.now ? new Date(payload.now) : new Date();
  const todayStr = payload.date || getTodayInZone(timeZone, now);

  let skipXpAward = Boolean(payload.skipXp);
  const enrichedPayload = { ...payload, eventId: eventDoc.eventId, timezone: timeZone, now };

  if (eventType === eventTypes.TASK_COMPLETED && !skipXpAward) {
    const Task = require('../tasks/task.model');
    const StudySession = require('../schedules/studySession.model');
    const sessionQuery = StudySession.exists({
      userId,
      taskId: payload.taskId || sourceId,
      status: { $ne: 'CANCELLED' }
    });
    if (dbSession && typeof sessionQuery.session === 'function') sessionQuery.session(dbSession);
    const hasLinkedSession = await sessionQuery;

    if (hasLinkedSession) {
      skipXpAward = true;
    } else if (!enrichedPayload.priority) {
      const taskQuery = Task.findById(payload.taskId || sourceId).lean();
      if (dbSession && typeof taskQuery.session === 'function') taskQuery.session(dbSession);
      const task = await taskQuery;
      enrichedPayload.priority = task ? task.priority : 'med';
    }
  } else if (eventType === eventTypes.FOCUS_COMPLETED && payload.plannedSessionId) {
    // Linked planned sessions award XP on STUDY_SESSION_COMPLETED only
    skipXpAward = true;
  }

  let xpResult = { awarded: false, amount: 0, duplicate: false };
  if (!skipXpAward) {
    xpResult = await xpService.awardXp(userId, eventType, sourceId, enrichedPayload, dbSession);
  }

  const updatedStreaks = [];
  for (const s of config.streaks) {
    const triggerList = Array.isArray(s.triggers) && s.triggers.length > 0 ? s.triggers : [s.trigger];
    if (!triggerList.includes(eventType)) continue;
    if (s.requireStrict && !payload.strict) continue;
    const streakDoc = await streakService.recordEvent(userId, s.key, todayStr, dbSession);
    if (streakDoc) updatedStreaks.push(streakDoc);
  }

  if (eventType !== eventTypes.FOCUS_BROKEN) {
    await challengeService.checkChallenges(userId, eventType, enrichedPayload, dbSession);
  }

  const countType = shouldCountActivity(eventType, enrichedPayload) ? eventType : null;
  const profile = await xpService.recomputeProfile(userId, dbSession, countType);
  const unlockedAchievements = await achievementService.evaluateAchievements(
    userId,
    profile,
    updatedStreaks.length > 0 ? updatedStreaks : null,
    dbSession
  );

  return { xpResult, profile, unlockedAchievements };
};

exports.processEvent = async (eventDoc) => {
  const claimed = await GamificationEvent.findOneAndUpdate(
    { _id: eventDoc._id, status: { $in: ['PENDING', 'FAILED'] } },
    { $set: { status: 'PROCESSING' }, $inc: { attempts: 1 } },
    { new: true }
  );
  if (!claimed) return null;

  try {
    let result;
    if (supportsTransactions()) {
      const session = await mongoose.startSession();
      try {
        await session.withTransaction(async () => {
          result = await runEventWork(claimed, session);
        });
      } finally {
        await session.endSession();
      }
    } else {
      result = await runEventWork(claimed, null);
    }

    await GamificationEvent.updateOne(
      { _id: claimed._id },
      { $set: { status: 'COMPLETED', lastError: null, processedAt: new Date() } }
    );
    return result;
  } catch (err) {
    const nextStatus = claimed.attempts >= claimed.maxAttempts ? 'FAILED' : 'PENDING';
    await GamificationEvent.updateOne(
      { _id: claimed._id },
      { $set: { status: nextStatus, lastError: err.message || 'Unknown gamification error' } }
    );
    throw err;
  }
};

exports.publishEvent = async (userId, eventType, sourceId, payload = {}) => {
  if (!userId || !eventType || sourceId === undefined || sourceId === null) return null;
  const normalizedSourceId = String(sourceId);
  const eventId = payload.eventId || buildEventId(userId, eventType, normalizedSourceId);

  let eventDoc;
  try {
    eventDoc = await GamificationEvent.create({
      eventId,
      userId,
      eventType,
      sourceId: normalizedSourceId,
      payload,
      status: 'PENDING'
    });
  } catch (err) {
    if (err.code !== 11000) throw err;
    eventDoc = await GamificationEvent.findOne({ eventId });
    if (!eventDoc || eventDoc.status === 'COMPLETED') {
      return { duplicate: true, eventId };
    }
  }

  return exports.processEvent(eventDoc);
};

exports.retryPendingEvents = async (limit = 25) => {
  const pending = await GamificationEvent.find({
    status: 'PENDING',
    $expr: { $lt: ['$attempts', '$maxAttempts'] }
  })
    .sort({ createdAt: 1 })
    .limit(limit);

  const results = [];
  for (const doc of pending) {
    try {
      results.push(await exports.processEvent(doc));
    } catch (err) {
      console.error('Retry gamification event failed:', doc.eventId, err.message);
    }
  }
  return results;
};

exports._internal = { buildEventId, runEventWork, shouldCountActivity };
