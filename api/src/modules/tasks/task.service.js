const Task = require('./task.model');
const StudySession = require('../schedules/studySession.model');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');

exports.create = async (userId, data) => Task.create({ ...data, userId });

exports.getAll = async (userId, filters) => {
  const query = { userId };
  if (filters.status) query.status = filters.status;
  if (filters.subjectId) query.subjectId = filters.subjectId;
  if (filters.fromDue || filters.toDue) {
    query.dueAt = {};
    if (filters.fromDue) query.dueAt.$gte = new Date(filters.fromDue);
    if (filters.toDue) query.dueAt.$lte = new Date(filters.toDue);
  }
  return Task.find(query).sort({ dueAt: 1 });
};

exports.update = async (id, userId, data) => {
  const task = await Task.findOne({ _id: id, userId });
  if (!task) return null;

  const wasDone = task.status === 'done';
  const isNowDone = data.status === 'done';

  if (data.status && isNowDone && !wasDone) {
    data.completedAt = new Date();
  }

  const updated = await Task.findOneAndUpdate({ _id: id, userId }, data, { new: true });

  // Idempotent emission of TASK_COMPLETED; linked planned sessions own XP instead of generic task XP
  if (!wasDone && updated.status === 'done') {
    const hasLinkedSession = await StudySession.exists({
      userId,
      taskId: updated._id,
      status: { $ne: 'CANCELLED' }
    });
    eventBus.emit(eventTypes.TASK_COMPLETED, {
      userId,
      taskId: updated._id,
      subjectId: updated.subjectId,
      skipXp: Boolean(hasLinkedSession)
    });
  }

  return updated;
};

exports.remove = async (id, userId) => Task.findOneAndDelete({ _id: id, userId });
