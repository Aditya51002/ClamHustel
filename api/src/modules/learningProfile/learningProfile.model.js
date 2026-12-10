const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const learningProfileSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true, unique: true },
  peakFocusPeriod: { type: String, enum: ['morning', 'afternoon', 'evening', 'night'] },
  preferredSessionMin: { type: Number },
  preferredBreakMin: { type: Number },
  weeklyStudyHoursTarget: { type: Number },
  hardestSubjectIds: [{ type: mongoose.Schema.Types.ObjectId, ref: 'Subject' }]
}, { timestamps: true });

const LearningProfile = mongoose.model('LearningProfile', learningProfileSchema);
deletionRegistry.registerModel(LearningProfile);
module.exports = LearningProfile;
