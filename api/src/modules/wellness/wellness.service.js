const WellnessExercise = require('./wellnessExercise.model');
const eventProcessor = require('../gamification/eventProcessor.service');
const eventTypes = require('../../events/types');

exports.recordExercise = async (userId, data) => {
  if (data.clientEventId) {
    const existing = await WellnessExercise.findOne({ userId, clientEventId: data.clientEventId }).lean();
    if (existing) {
      return { exercise: existing, xpAwarded: 0, duplicate: true };
    }
  }

  const isCompleted = data.completed === true && (data.type !== 'breathing' || (data.cyclesCompleted ?? 1) >= 1);

  let exercise;
  try {
    exercise = await WellnessExercise.create({
      userId,
      type: data.type,
      pattern: data.pattern,
      cyclesCompleted: data.cyclesCompleted ?? 0,
      durationSec: data.durationSec ?? 0,
      completed: isCompleted,
      clientEventId: data.clientEventId
    });
  } catch (err) {
    if (err.code === 11000 && data.clientEventId) {
      const existing = await WellnessExercise.findOne({ userId, clientEventId: data.clientEventId }).lean();
      return { exercise: existing, xpAwarded: 0, duplicate: true };
    }
    throw err;
  }

  let xpAwarded = 0;
  if (isCompleted) {
    const eventType = data.type === 'breathing'
      ? eventTypes.BREATHING_COMPLETED
      : eventTypes.GROUNDING_COMPLETED;
    const res = await eventProcessor.publishEvent(userId, eventType, exercise._id.toString(), {
      completed: true,
      cyclesCompleted: exercise.cyclesCompleted,
      durationSec: exercise.durationSec
    });
    xpAwarded = res?.xpResult?.awarded ? res.xpResult.amount : 0;
  }

  return { exercise, xpAwarded, duplicate: false };
};
