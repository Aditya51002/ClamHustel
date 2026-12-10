const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const moodEntrySchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  score: { type: Number, required: true, min: 1, max: 5 },
  tags: [{ type: String }],
  note: { type: String },
  loggedAt: { type: Date, default: Date.now }
});

const MoodEntry = mongoose.model('MoodEntry', moodEntrySchema);
deletionRegistry.registerModel(MoodEntry);
module.exports = MoodEntry;
