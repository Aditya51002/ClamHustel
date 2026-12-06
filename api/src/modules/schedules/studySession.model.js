const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const studySessionSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  subjectId: { type: mongoose.Schema.Types.ObjectId, ref: 'Subject', required: true },
  taskId: { type: mongoose.Schema.Types.ObjectId, ref: 'Task' },
  date: { type: String, required: true }, // yyyy-mm-dd
  startMin: { type: Number, required: true },
  durationMin: { type: Number, required: true },
  goal: { type: String },
  source: { type: String, enum: ['manual', 'ai'], default: 'manual' },
  done: { type: Boolean, default: false }
}, { timestamps: true });

const StudySession = mongoose.model('StudySession', studySessionSchema);
deletionRegistry.registerModel(StudySession);
module.exports = StudySession;
