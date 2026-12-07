const express = require('express');
const router = express.Router();
const controller = require('./wellness.controller');
const { completeExerciseSchema } = require('./wellness.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);
router.post('/exercises/complete', validate(completeExerciseSchema), asyncHandler(controller.completeExercise));

module.exports = router;
