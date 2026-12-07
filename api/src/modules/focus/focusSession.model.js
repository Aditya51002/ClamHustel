const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const focusSessionSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  mode: { type: String, enum: ['normal', 'strict'], default: 'normal' },
  status: { type: String, enum: ['running', 'completed', 'broken'], default: 'running' },
  plannedMin: { type: Number, required: true },
  actualMin: { type: Number, default: 0 },
  startedAt: { type: Date, required: true },
  endedAt: { type: Date },
  completed: { type: Boolean, default: false },
  distractionCount: { type: Number, default: 0 },
  themeId: { type: String, default: 'default' },
  subjectId: { type: String },
  taskName: { type: String, trim: true, maxlength: 120 },
  plannedSessionId: { type: mongoose.Schema.Types.ObjectId, ref: 'StudySession', default: null }
}, { timestamps: true });

focusSessionSchema.index({ userId: 1, startedAt: -1 });

const FocusSession = mongoose.model('FocusSession', focusSessionSchema);
deletionRegistry.registerModel(FocusSession);
module.exports = FocusSession;
