const express = require('express');
const router = express.Router();
const controller = require('./focus.controller');
const { startSessionSchema, endSessionSchema, batchDistractionsSchema, getStatsSchema } = require('./focus.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.post('/sessions', validate(startSessionSchema), asyncHandler(controller.start));
router.patch('/sessions/:id/end', validate(endSessionSchema), asyncHandler(controller.end));
router.post('/sessions/:id/distractions', validate(batchDistractionsSchema), asyncHandler(controller.distractions));
router.get('/stats', validate(getStatsSchema), asyncHandler(controller.stats));

module.exports = router;
