const FocusSession = require('./focusSession.model');
const DistractionAttempt = require('./distractionAttempt.model');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');
const AppError = require('../../utils/AppError');

exports.startSession = async (userId, data) => {
  return await FocusSession.create({ ...data, userId });
};

exports.endSession = async (id, userId, completed, actualMin) => {
  const session = await FocusSession.findOne({ _id: id, userId });
  if (!session) throw new AppError('Focus session not found', 404, 'NOT_FOUND');

  session.completed = completed;
  session.actualMin = actualMin;
  session.endedAt = new Date();
  await session.save();

  if (completed) {
    eventBus.emit(eventTypes.FOCUS_COMPLETED, {
      userId,
      sessionId: session._id,
      focusMin: actualMin,
      strict: session.mode === 'strict'
    });
  } else {
    eventBus.emit(eventTypes.FOCUS_BROKEN, {
      userId,
      sessionId: session._id
    });
  }

  return session;
};

exports.batchDistractions = async (sessionId, userId, attempts) => {
  const session = await FocusSession.findOne({ _id: sessionId, userId });
  if (!session) throw new AppError('Focus session not found', 404, 'NOT_FOUND');

  const docs = attempts.map(a => ({ ...a, userId, sessionId }));
  await DistractionAttempt.insertMany(docs);

  session.distractionCount += attempts.length;
  await session.save();

  return { recorded: attempts.length };
};

exports.getStats = async (userId, days) => {
  const from = new Date();
  from.setDate(from.getDate() - days);

  const sessions = await FocusSession.find({ userId, startedAt: { $gte: from } }).lean();
  const totalMinutes = sessions.reduce((acc, s) => acc + s.actualMin, 0);
  const completedCount = sessions.filter(s => s.completed).length;
  const completionRate = sessions.length > 0 ? Math.round((completedCount / sessions.length) * 100) : 0;

  const distractions = await DistractionAttempt.aggregate([
    { $match: { userId: require('mongoose').Types.ObjectId.createFromHexString(userId), createdAt: { $gte: from } } },
    { $group: { _id: '$packageName', label: { $first: '$appLabel' }, count: { $sum: 1 } } },
    { $sort: { count: -1 } },
    { $limit: 5 }
  ]);

  return {
    totalMinutes,
    completionRate,
    totalSessions: sessions.length,
    topDistractingApps: distractions
  };
};
