const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const proposedSessionSchema = new mongoose.Schema({
  subjectId: { type: mongoose.Schema.Types.ObjectId, ref: 'Subject', required: true },
  taskId: { type: mongoose.Schema.Types.ObjectId, ref: 'Task' },
  title: { type: String, trim: true, maxlength: 200 },
  date: { type: String, required: true }, // YYYY-MM-DD
  startMin: { type: Number, required: true, min: 0, max: 1439 },
  durationMin: { type: Number, required: true, min: 1, max: 480 },
  goal: { type: String, trim: true, maxlength: 500 },
  priority: { type: String, enum: ['low', 'med', 'high'], default: 'med' },
  sessionType: { type: String, enum: ['FOCUS', 'SHORT_BREAK', 'LONG_BREAK'], default: 'FOCUS' }
}, { _id: false });

const availabilityWindowSchema = new mongoose.Schema({
  day: { type: Number, required: true, min: 0, max: 7 },
  startMin: { type: Number, required: true, min: 0, max: 1439 },
  endMin: { type: Number, required: true, min: 1, max: 1440 }
}, { _id: false });

const studyPlanSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true, index: true },
  title: { type: String, required: true, trim: true, maxlength: 200 },
  summary: { type: String, trim: true, maxlength: 2000 },
  status: {
    type: String,
    enum: ['DRAFT', 'ACCEPTED', 'REJECTED', 'ACTIVE', 'COMPLETED', 'ARCHIVED'],
    default: 'DRAFT'
  },
  generationId: { type: String, required: true },
  parentPlanId: { type: mongoose.Schema.Types.ObjectId, ref: 'StudyPlan' },
  version: { type: Number, default: 1, min: 1 },
  inputConfig: {
    startDate: { type: String },
    horizonDays: { type: Number },
    targetExamDate: { type: String },
    subjectIds: [{ type: mongoose.Schema.Types.ObjectId, ref: 'Subject' }],
    subjectExamDates: { type: mongoose.Schema.Types.Mixed },
    subjectPriorities: { type: mongoose.Schema.Types.Mixed },
    taskIds: [{ type: mongoose.Schema.Types.ObjectId, ref: 'Task' }],
    availability: [availabilityWindowSchema],
    maxDailyMinutes: { type: Number },
    preferredStudyPeriod: { type: String },
    breakMinutes: { type: Number },
    preferredSessionMinutes: { type: Number },
    requirements: { type: String },
    includeExistingTasks: { type: Boolean, default: true },
    taskSelectionMode: { type: String, enum: ['ALL', 'SELECTED', 'NONE'] },
    useLearningProfile: { type: Boolean, default: true },
    includeMoodContext: { type: Boolean, default: false }
  },
  proposedSessions: [proposedSessionSchema],
  warnings: [{ type: String }],
  acceptedAt: { type: Date },
  rejectedAt: { type: Date },
  archivedAt: { type: Date }
}, { timestamps: true });

studyPlanSchema.index({ userId: 1, createdAt: -1 });
studyPlanSchema.index({ userId: 1, status: 1 });

const StudyPlan = mongoose.model('StudyPlan', studyPlanSchema);
deletionRegistry.registerModel(StudyPlan);
module.exports = StudyPlan;
