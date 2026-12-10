const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const streakHistoryEntrySchema = new mongoose.Schema({
  date: { type: String, required: true },
  count: { type: Number, default: 1 }
}, { _id: false });

const streakSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  key: { type: String, required: true },
  current: { type: Number, default: 0 },
  longest: { type: Number, default: 0 },
  lastDate: { type: String },
  history: { type: [streakHistoryEntrySchema], default: [] }
});

streakSchema.index({ userId: 1, key: 1 }, { unique: true });

const Streak = mongoose.model('Streak', streakSchema);
deletionRegistry.registerModel(Streak);
module.exports = Streak;
