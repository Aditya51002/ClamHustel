const supportService = require('./support.service');

exports.getHelplines = async (req, res) => {
  const result = await supportService.getHelplines(req.query.country);
  res.json(result);
};

exports.getNearby = async (req, res) => {
  const { lat, lng, radiusM } = req.query;
  const result = await supportService.getNearby(lat, lng, radiusM);
  res.json(result);
};
