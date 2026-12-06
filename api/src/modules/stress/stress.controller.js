const stressService = require('./stress.service');

exports.getAssessment = (req, res) => {
  res.json({ items: stressService.getAssessmentItems() });
};

exports.submitAssessment = async (req, res) => {
  const result = await stressService.saveAssessment(req.user.id, req.body.answers);
  res.status(201).json(result);
};
