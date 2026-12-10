const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const pomodoroSessionSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  subjectId: { type: mongoose.Schema.Types.ObjectId, ref: 'Subject' },
  taskId: { type: mongoose.Schema.Types.ObjectId, ref: 'Task' },
  focusMin: { type: Number, required: true },
  startedAt: { type: Date, required: true }
}, { timestamps: true });

const PomodoroSession = mongoose.model('PomodoroSession', pomodoroSessionSchema);
deletionRegistry.registerModel(PomodoroSession);
module.exports = PomodoroSession;
