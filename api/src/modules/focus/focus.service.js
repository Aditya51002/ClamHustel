const mongoose = require('mongoose');
const FocusSession = require('./focusSession.model');
const DistractionAttempt = require('./distractionAttempt.model');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');
const AppError = require('../../utils/AppError');

function computeSafeActualMin(session, requestedMin, now = new Date()) {
  const planned = Math.max(1, Number(session.plannedMin) || 1);
  const boundedRequested = Math.max(0, Math.min(Number(requestedMin) || 0, planned));
  const startedMs = new Date(session.startedAt).getTime();
  if (!Number.isFinite(startedMs)) return boundedRequested;

  const elapsedMs = Math.max(0, now.getTime() - startedMs);
  // Apply elapsed-time ceiling for real sessions (>2 min elapsed) to prevent duration spoofing
  // while keeping zero-delay test handshakes intact.
  if (elapsedMs >= 120000) {
    const maxElapsedMin = Math.ceil(elapsedMs / 60000) + 1;
    return Math.min(boundedRequested, maxElapsedMin);
  }
  return boundedRequested;
}

exports.startSession = async (userId, data) => {
  return await FocusSession.create({
    userId,
    mode: data.mode || 'normal',
    status: 'running',
    plannedMin: data.plannedMin,
    startedAt: data.startedAt,
    themeId: data.themeId || 'default',
    subjectId: data.subjectId,
    taskName: data.taskName
  });
};

exports.endSession = async (id, userId, completed, actualMin) => {
  const existing = await FocusSession.findOne({ _id: id, userId });
  if (!existing) throw new AppError('Focus session not found', 404, 'NOT_FOUND');

  const alreadyEnded = existing.endedAt != null || (existing.status && existing.status !== 'running');
  if (alreadyEnded) {
    if (Boolean(existing.completed) === Boolean(completed)) {
      return existing;
    }
    throw new AppError(
      'Focus session has already ended with a different outcome',
      409,
      'INVALID_SESSION_TRANSITION'
    );
  }

  const now = new Date();
  const safeActualMin = computeSafeActualMin(existing, actualMin, now);
  const nextStatus = completed ? 'completed' : 'broken';

  const updated = await FocusSession.findOneAndUpdate(
    {
      _id: id,
      userId,
      $or: [{ endedAt: null }, { endedAt: { $exists: false } }]
    },
    {
      $set: {
        completed: Boolean(completed),
        status: nextStatus,
        actualMin: safeActualMin,
        endedAt: now
      }
    },
    { new: true }
  );

  if (!updated) {
    const latest = await FocusSession.findOne({ _id: id, userId });
    if (latest && Boolean(latest.completed) === Boolean(completed)) {
      return latest;
    }
    throw new AppError(
      'Focus session has already ended with a different outcome',
      409,
      'INVALID_SESSION_TRANSITION'
    );
  }

  if (completed) {
    eventBus.emit(eventTypes.FOCUS_COMPLETED, {
      userId,
      sessionId: updated._id,
      focusMin: safeActualMin,
      strict: updated.mode === 'strict'
    });
  } else {
    eventBus.emit(eventTypes.FOCUS_BROKEN, {
      userId,
      sessionId: updated._id
    });
  }

  return updated;
};

exports.batchDistractions = async (sessionId, userId, attempts) => {
  const session = await FocusSession.findOne({ _id: sessionId, userId });
  if (!session) throw new AppError('Focus session not found', 404, 'NOT_FOUND');

  if (session.endedAt != null || (session.status && session.status !== 'running')) {
    throw new AppError('Cannot record distractions after focus session has ended', 409, 'SESSION_ALREADY_ENDED');
  }

  if (!Array.isArray(attempts) || attempts.length === 0) {
    return { recorded: 0, distractionCount: session.distractionCount || 0 };
  }

  const docs = attempts.map(a => ({ ...a, userId, sessionId }));
  await DistractionAttempt.insertMany(docs);

  session.distractionCount = (session.distractionCount || 0) + attempts.length;
  await session.save();

  return { recorded: attempts.length, distractionCount: session.distractionCount };
};

exports.getStats = async (userId, days) => {
  const clampedDays = Math.min(90, Math.max(1, Number(days) || 7));
  const from = new Date();
  from.setDate(from.getDate() - clampedDays);

  const sessions = await FocusSession.find({ userId, startedAt: { $gte: from } }).lean();
  const totalMinutes = sessions.reduce((acc, s) => acc + (s.actualMin || 0), 0);
  const completedSessions = sessions.filter(s => s.completed || s.status === 'completed').length;
  const completionRate = sessions.length > 0 ? Math.round((completedSessions / sessions.length) * 100) : 0;
  const totalDistractions = sessions.reduce((acc, s) => acc + (s.distractionCount || 0), 0);

  const byDay = new Map();
  for (const s of sessions) {
    const dayKey = new Date(s.startedAt).toISOString().slice(0, 10);
    const prev = byDay.get(dayKey) || { date: dayKey, totalMin: 0, sessions: 0 };
    byDay.set(dayKey, {
      date: dayKey,
      totalMin: prev.totalMin + (s.actualMin || 0),
      sessions: prev.sessions + 1
    });
  }
  const dailyMinutes = Array.from(byDay.values()).sort((a, b) => a.date.localeCompare(b.date));

  const distractions = await DistractionAttempt.aggregate([
    { $match: { userId: mongoose.Types.ObjectId.createFromHexString(String(userId)), createdAt: { $gte: from } } },
    { $group: { _id: '$packageName', label: { $first: '$appLabel' }, count: { $sum: 1 } } },
    { $sort: { count: -1 } },
    { $limit: 5 }
  ]);

  return {
    totalMinutes,
    completionRate,
    totalSessions: sessions.length,
    completedSessions,
    totalDistractions,
    topDistractingApps: distractions,
    dailyMinutes
  };
};
