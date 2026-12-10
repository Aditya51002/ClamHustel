const mongoose = require('mongoose');
const { MongoMemoryServer } = require('mongodb-memory-server');
const config = require('./config');
const app = require('./app');
require('./events/listeners');

async function start() {
  let mongoUri = config.MONGO_URI;
  try {
    const mongoServer = await MongoMemoryServer.create();
    mongoUri = mongoServer.getUri();
    console.log('Using in-memory MongoDB instance');
  } catch (err) {
    console.log('Using configured MongoDB URI:', mongoUri);
  }

  mongoose.connect(mongoUri)
    .then(() => {
      console.log('MongoDB connection successful!');
      app.listen(config.PORT, () => {
        console.log(`Server running on port ${config.PORT}`);
      });
    })
    .catch((err) => {
      console.error('MongoDB connection error:', err);
      process.exit(1);
    });
}

start();
