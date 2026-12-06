const mongoose = require('mongoose');
const config = require('./config');
const app = require('./app');
require('./events/listeners');

mongoose.connect(config.MONGO_URI)
  .then(() => {
    console.log('MongoDB connection successful!');
    const server = app.listen(config.PORT, () => {
      console.log(`Server running on port ${config.PORT}`);
    });
  })
  .catch((err) => {
    console.error('MongoDB connection error:', err);
    process.exit(1);
  });
