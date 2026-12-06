const progressService = require('./progress.service');

exports.getOverview = async (req, res) => {
  const overview = await progressService.getOverview(req.user.id);
  res.json(overview);
};
