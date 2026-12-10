const PomodoroSession = require('./pomodoro.model');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');

exports.createSession = async (userId, data) => {
  const session = await PomodoroSession.create({ ...data, userId });
  eventBus.emit(eventTypes.POMODORO_COMPLETED, { userId, sessionId: session._id, focusMin: session.focusMin });
  return session;
};

exports.getSessions = async (userId) => {
  return PomodoroSession.find({ userId }).sort({ startedAt: -1 });
};
