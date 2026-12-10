const JournalEntry = require('./journal.model');
const aiClient = require('../ai/aiClient');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');

exports.createJournal = async (userId, data) => {
  const entry = await JournalEntry.create({ ...data, userId });
  eventBus.emit(eventTypes.JOURNAL_WRITTEN, { userId, journalId: entry._id });

  // Async analyze
  aiClient.analyzeJournal(entry.body)
    .then(res => {
      JournalEntry.findByIdAndUpdate(entry._id, {
        sentiment: res.sentiment,
        themes: res.themes,
        crisis: res.crisis
      }).exec();
    })
    .catch(console.error);
    
  return entry;
};

exports.updateJournal = async (id, userId, data) => {
  const entry = await JournalEntry.findOneAndUpdate({ _id: id, userId }, data, { new: true });
  if (entry && data.body) {
    aiClient.analyzeJournal(entry.body)
      .then(res => {
        JournalEntry.findByIdAndUpdate(entry._id, {
          sentiment: res.sentiment,
          themes: res.themes,
          crisis: res.crisis
        }).exec();
      })
      .catch(console.error);
  }
  return entry;
};

exports.deleteJournal = async (id, userId) => {
  return await JournalEntry.findOneAndDelete({ _id: id, userId });
};

exports.getJournals = async (userId, cursor, limit) => {
  const query = { userId };
  if (cursor) {
    query._id = { $lt: cursor };
  }
  
  const entries = await JournalEntry.find(query)
    .sort({ _id: -1 })
    .limit(limit + 1); // +1 to check if there is a next page
    
  const hasNextPage = entries.length > limit;
  if (hasNextPage) entries.pop();
  
  return {
    entries,
    nextCursor: hasNextPage ? entries[entries.length - 1]._id : null
  };
};
