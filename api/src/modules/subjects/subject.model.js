const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const subjectSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  name: { type: String, required: true },
  color: { type: String, default: '#3b82f6' },
  difficulty: { type: Number, min: 1, max: 5, default: 3 },
  examDate: { type: Date }
}, { timestamps: true });

const Subject = mongoose.model('Subject', subjectSchema);
deletionRegistry.registerModel(Subject);
module.exports = Subject;
