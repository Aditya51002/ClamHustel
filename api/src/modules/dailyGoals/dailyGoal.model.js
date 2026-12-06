const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const dailyGoalSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  date: { type: String, required: true }, // yyyy-mm-dd
  targetMin: { type: Number, required: true, default: 120 },
  achievedMin: { type: Number, required: true, default: 0 },
  metEmitted: { type: Boolean, default: false }
}, { timestamps: true });

const DailyGoal = mongoose.model('DailyGoal', dailyGoalSchema);
deletionRegistry.registerModel(DailyGoal);
module.exports = DailyGoal;
