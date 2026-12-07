const wellnessService = require('./wellness.service');

exports.completeExercise = async (req, res) => {
  const result = await wellnessService.recordExercise(req.user.id, req.body);
  res.status(result.duplicate ? 200 : 201).json(result);
};
