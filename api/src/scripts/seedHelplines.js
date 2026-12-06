const mongoose = require('mongoose');
const fs = require('fs');
const path = require('path');
const SupportResource = require('../modules/support/supportResource.model');
const config = require('../config');

async function seed() {
  try {
    await mongoose.connect(config.MONGO_URI);
    console.log('Connected to MongoDB for seeding...');

    await SupportResource.deleteMany({});

    const dataDir = path.join(__dirname, '../data');
    const files = fs.readdirSync(dataDir).filter(f => f.startsWith('helplines.'));

    for (const file of files) {
      const filePath = path.join(dataDir, file);
      const content = JSON.parse(fs.readFileSync(filePath, 'utf-8'));
      await SupportResource.insertMany(content);
      console.log(`Seeded helplines from ${file}`);
    }

    console.log('Seeding completed successfully.');
    process.exit(0);
  } catch (err) {
    console.error('Seeding failed:', err);
    process.exit(1);
  }
}

seed();
