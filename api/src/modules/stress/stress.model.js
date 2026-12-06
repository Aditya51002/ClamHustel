const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const stressAssessmentSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  answers: [{ type: Number, required: true, min: 0, max: 4 }],
  score: { type: Number, required: true },
  band: { type: String, required: true, enum: ['low', 'moderate', 'high'] },
}, { timestamps: true });

const StressAssessment = mongoose.model('StressAssessment', stressAssessmentSchema);
deletionRegistry.registerModel(StressAssessment);
module.exports = StressAssessment;
