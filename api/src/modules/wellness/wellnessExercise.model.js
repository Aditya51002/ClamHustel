const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const wellnessExerciseSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  type: { type: String, enum: ['breathing', 'grounding'], required: true },
  pattern: { type: String },
  cyclesCompleted: { type: Number, default: 0 },
  durationSec: { type: Number, default: 0 },
  completed: { type: Boolean, default: false },
  clientEventId: { type: String },
  completedAt: { type: Date, default: Date.now }
});

wellnessExerciseSchema.index(
  { userId: 1, clientEventId: 1 },
  { unique: true, partialFilterExpression: { clientEventId: { $type: 'string' } } }
);
wellnessExerciseSchema.index({ userId: 1, completedAt: -1 });

const WellnessExercise = mongoose.model('WellnessExercise', wellnessExerciseSchema);
deletionRegistry.registerModel(WellnessExercise);
module.exports = WellnessExercise;
