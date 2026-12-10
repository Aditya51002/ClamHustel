const express = require('express');
const router = express.Router();
const controller = require('./insights.controller');
const { getInsightsSchema } = require('./insights.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.get('/', validate(getInsightsSchema), asyncHandler(controller.getInsights));

module.exports = router;
