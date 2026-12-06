const insightsService = require('./insights.service');

exports.getInsights = async (req, res) => {
  const result = await insightsService.getInsights(req.user.id, req.query.days);
  res.json(result);
};
