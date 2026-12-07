const progressService = require('./progress.service');

exports.getOverview = async (req, res) => {
  const days = req.query.days;
  const overview = await progressService.getOverview(req.user.id, days);
  res.json(overview);
};
