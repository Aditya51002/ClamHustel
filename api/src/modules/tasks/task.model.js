const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const taskSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  subjectId: { type: mongoose.Schema.Types.ObjectId, ref: 'Subject' },
  title: { type: String, required: true },
  dueAt: { type: Date },
  priority: { type: String, enum: ['low', 'med', 'high'], default: 'med' },
  estimatedMin: { type: Number, default: 30 },
  status: { type: String, enum: ['todo', 'doing', 'done'], default: 'todo' },
  completedAt: { type: Date }
}, { timestamps: true });

const Task = mongoose.model('Task', taskSchema);
deletionRegistry.registerModel(Task);
module.exports = Task;
