const express = require('express');
const mongoose = require('mongoose');
const router = express.Router();

router.get('/', (req, res) => {
  res.status(200).json({
    status: 'ok',
    mongoConnectionState: mongoose.connection.readyState
  });
});

module.exports = router;
