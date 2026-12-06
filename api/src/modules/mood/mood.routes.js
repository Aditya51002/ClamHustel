const express = require('express');
const router = express.Router();
const controller = require('./mood.controller');
const { createMoodSchema, getMoodsSchema, getSummarySchema } = require('./mood.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .post(validate(createMoodSchema), asyncHandler(controller.createMood))
  .get(validate(getMoodsSchema), asyncHandler(controller.getMoods));

router.get('/summary', validate(getSummarySchema), asyncHandler(controller.getSummary));

module.exports = router;
