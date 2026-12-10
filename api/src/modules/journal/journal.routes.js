const express = require('express');
const router = express.Router();
const controller = require('./journal.controller');
const { createJournalSchema, updateJournalSchema, getJournalsSchema } = require('./journal.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .post(validate(createJournalSchema), asyncHandler(controller.createJournal))
  .get(validate(getJournalsSchema), asyncHandler(controller.getJournals));

router.route('/:id')
  .patch(validate(updateJournalSchema), asyncHandler(controller.updateJournal))
  .delete(asyncHandler(controller.deleteJournal));

module.exports = router;
