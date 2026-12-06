const express = require('express');
const router = express.Router();
const controller = require('./support.controller');
const { getHelplinesSchema, getNearbySchema } = require('./support.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.get('/helplines', validate(getHelplinesSchema), asyncHandler(controller.getHelplines));
router.get('/nearby', validate(getNearbySchema), asyncHandler(controller.getNearby));

module.exports = router;
