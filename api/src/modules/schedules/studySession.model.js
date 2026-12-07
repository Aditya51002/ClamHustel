const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const SESSION_STATUSES = ['SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'MISSED', 'CANCELLED'];

const studySessionSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  subjectId: { type: mongoose.Schema.Types.ObjectId, ref: 'Subject', required: true },
  taskId: { type: mongoose.Schema.Types.ObjectId, ref: 'Task' },
  planId: { type: mongoose.Schema.Types.ObjectId, ref: 'StudyPlan' },
  title: { type: String, trim: true, maxlength: 200 },
  date: { type: String, required: true }, // yyyy-mm-dd
  startMin: { type: Number, required: true },
  durationMin: { type: Number, required: true },
  goal: { type: String },
  priority: { type: String, enum: ['low', 'med', 'high'], default: 'med' },
  source: { type: String, enum: ['manual', 'ai'], default: 'manual' },
  status: { type: String, enum: SESSION_STATUSES, default: 'SCHEDULED', index: true },
  timezone: { type: String, default: 'UTC' },
  scheduledStartAt: { type: Date },
  scheduledEndAt: { type: Date },
  actualStartedAt: { type: Date, default: null },
  completedAt: { type: Date, default: null },
  missedAt: { type: Date, default: null },
  cancelledAt: { type: Date, default: null },
  lateStartMinutes: { type: Number, default: 0, min: 0 },
  xpEarned: { type: Number, default: 0, min: 0 },
  xpAwarded: { type: Boolean, default: false },
  requiresAttention: { type: Boolean, default: false },
  rescheduledCount: { type: Number, default: 0, min: 0 },
  lastRescheduledAt: { type: Date, default: null },
  focusSessionId: { type: mongoose.Schema.Types.ObjectId, ref: 'FocusSession', default: null },
  originalDate: { type: String, default: null },
  originalStartMin: { type: Number, default: null },
  originalDurationMin: { type: Number, default: null },
  originalScheduledStartAt: { type: Date, default: null },
  originalScheduledEndAt: { type: Date, default: null },
  extensionMinutes: { type: Number, default: 0, min: 0 },
  extensionCount: { type: Number, default: 0, min: 0 },
  adjustmentReason: { type: String, default: null },
  lastExtensionEventId: { type: String, default: null },
  adjustmentHistory: {
    type: [{
      previousDate: String,
      previousStartMin: Number,
      previousDurationMin: Number,
      newDate: String,
      newStartMin: Number,
      newDurationMin: Number,
      reason: String,
      adjustedAt: Date
    }],
    default: []
  },
  done: { type: Boolean, default: false }
}, { timestamps: true });

studySessionSchema.index({ userId: 1, date: 1, startMin: 1 });
studySessionSchema.index({ userId: 1, status: 1, date: 1 });

const StudySession = mongoose.model('StudySession', studySessionSchema);
StudySession.STATUSES = SESSION_STATUSES;
deletionRegistry.registerModel(StudySession);
module.exports = StudySession;
