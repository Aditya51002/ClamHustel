const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const focusSessionSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  mode: { type: String, enum: ['normal', 'strict'], default: 'normal' },
  plannedMin: { type: Number, required: true },
  actualMin: { type: Number, default: 0 },
  startedAt: { type: Date, required: true },
  endedAt: { type: Date },
  completed: { type: Boolean, default: false },
  distractionCount: { type: Number, default: 0 },
  themeId: { type: String, default: 'default' }
}, { timestamps: true });

const FocusSession = mongoose.model('FocusSession', focusSessionSchema);
deletionRegistry.registerModel(FocusSession);
module.exports = FocusSession;
