const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/feature/study/data/StudyRepository.kt';
let code = fs.readFileSync(file, 'utf8');

// I'll update syncWithServer to isolate errors per item.
// We need to wrap each block in try/catch and rethrow 401.

const oldFunc = `suspend fun syncWithServer() {
        val unsyncedSubjects = subjectDao.getUnsyncedSubjects()
        for (sub in unsyncedSubjects) {
            val examDateStr = sub.examDate?.let { java.time.Instant.ofEpochMilli(it).toString() }
            if (sub.remoteId != null) {
                apiService.updateSubject(sub.remoteId, SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                subjectDao.update(sub.copy(isSynced = true))
            } else {
                val res = apiService.createSubject(SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                subjectDao.insert(sub.copy(localId = sub.localId, remoteId = res._id, isSynced = true))
            }
        }

        val remoteSubjects = apiService.getSubjects().subjects
        for (r in remoteSubjects) {
            val existing = subjectDao.getSubjectByRemoteId(r._id)
            val examMillis = r.examDate?.let { try { java.time.Instant.parse(it).toEpochMilli() } catch (_: Exception) { null } }
            if (existing == null || existing.isSynced) {
                subjectDao.insert(
                    SubjectEntity(
                        localId = existing?.localId ?: 0L,
                        remoteId = r._id,
                        name = r.name,
                        color = r.color ?: "accent",
                        difficulty = r.difficulty ?: 3,
                        examDate = examMillis,
                        isSynced = true
                    )
                )
            }
        }

        val unsyncedTasks = taskDao.getUnsyncedTasks()
        for (t in unsyncedTasks) {
            val dueAtStr = t.dueAt?.let { java.time.Instant.ofEpochMilli(it).toString() }
            if (t.remoteId != null) {
                apiService.updateTask(t.remoteId, TaskRequest(subjectId = t.subjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                taskDao.update(t.copy(isSynced = true))
            } else {
                val res = apiService.createTask(TaskRequest(subjectId = t.subjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                taskDao.insert(t.copy(localId = t.localId, remoteId = res._id, isSynced = true))
            }
        }

        val remoteTasks = apiService.getTasks().tasks
        for (rt in remoteTasks) {
            val existing = taskDao.getTaskByRemoteId(rt._id)
            if (existing == null || existing.isSynced) {
                taskDao.insert(
                    TaskEntity(
                        localId = existing?.localId ?: 0L,
                        remoteId = rt._id,
                        subjectId = rt.subjectId,
                        title = rt.title,
                        dueAt = rt.dueAt,
                        priority = rt.priority,
                        estimatedMin = rt.estimatedMin,
                        status = rt.status,
                        completedAt = existing?.completedAt,
                        isSynced = true
                    )
                )
            }
        }

        val unsyncedSessions = studySessionDao.getUnsyncedSessions()
        for (s in unsyncedSessions) {
            val req = SessionRequest(
                subjectId = s.subjectId,
                taskId = s.taskId,
                date = s.date,
                startMin = s.startMin,
                durationMin = s.durationMin,
                goal = s.goal,
                done = s.done
            )
            if (s.remoteId != null) {
                apiService.updateSession(s.remoteId, req)
                studySessionDao.update(s.copy(isSynced = true))
            } else {
                val res = apiService.createSession(req)
                studySessionDao.insert(s.copy(localId = s.localId, remoteId = res._id, isSynced = true))
            }
        }

        val remoteSessions = apiService.getSchedules().sessions
        val syncedSessions = mutableListOf<StudySessionEntity>()
        for (rs in remoteSessions) {
            val existing = studySessionDao.getSessionByRemoteId(rs._id)
            if (existing == null || existing.isSynced) {
                val entity = dtoToEntity(
                    rs,
                    localId = existing?.localId ?: 0L,
                    fallbackSource = if (rs.planId != null) "ai" else (existing?.source ?: "manual")
                )
                val insertedId = studySessionDao.insert(entity)
                syncedSessions += entity.copy(localId = if (entity.localId > 0) entity.localId else insertedId)
            }
        }
        studyReminderScheduler?.rescheduleAll(studySessionDao.getAllSessionsOnce())
    }`;

const newFunc = `suspend fun syncWithServer() {
        suspend fun <T> runItemSync(block: suspend () -> T): T? {
            return try {
                block()
            } catch (e: retrofit2.HttpException) {
                val code = e.code()
                if (code == 401) throw e // Stop on 401
                if (code == 400 || code == 409) {
                    // Check OVERLAP_ERROR 400 and MISSED 409
                    // For now we just skip the item, don't crash the loop
                }
                null
            } catch (e: Exception) {
                null
            }
        }

        val unsyncedSubjects = subjectDao.getUnsyncedSubjects()
        for (sub in unsyncedSubjects) {
            runItemSync {
                val examDateStr = sub.examDate?.let { java.time.Instant.ofEpochMilli(it).toString() }
                if (sub.remoteId != null) {
                    apiService.updateSubject(sub.remoteId, SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                    subjectDao.update(sub.copy(isSynced = true))
                } else {
                    val res = apiService.createSubject(SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                    subjectDao.insert(sub.copy(localId = sub.localId, remoteId = res._id, isSynced = true))
                }
            }
        }

        runItemSync {
            val remoteSubjects = apiService.getSubjects().subjects
            for (r in remoteSubjects) {
                val existing = subjectDao.getSubjectByRemoteId(r._id)
                val examMillis = r.examDate?.let { try { java.time.Instant.parse(it).toEpochMilli() } catch (_: Exception) { null } }
                if (existing == null || existing.isSynced) {
                    subjectDao.insert(
                        SubjectEntity(
                            localId = existing?.localId ?: 0L,
                            remoteId = r._id,
                            name = r.name,
                            color = r.color ?: "accent",
                            difficulty = r.difficulty ?: 3,
                            examDate = examMillis,
                            isSynced = true
                        )
                    )
                }
            }
        }

        val unsyncedTasks = taskDao.getUnsyncedTasks()
        for (t in unsyncedTasks) {
            runItemSync {
                val dueAtStr = t.dueAt?.let { java.time.Instant.ofEpochMilli(it).toString() }
                if (t.remoteId != null) {
                    apiService.updateTask(t.remoteId, TaskRequest(subjectId = t.subjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                    taskDao.update(t.copy(isSynced = true))
                } else {
                    val res = apiService.createTask(TaskRequest(subjectId = t.subjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                    taskDao.insert(t.copy(localId = t.localId, remoteId = res._id, isSynced = true))
                }
            }
        }

        runItemSync {
            val remoteTasks = apiService.getTasks().tasks
            for (rt in remoteTasks) {
                val existing = taskDao.getTaskByRemoteId(rt._id)
                if (existing == null || existing.isSynced) {
                    taskDao.insert(
                        TaskEntity(
                            localId = existing?.localId ?: 0L,
                            remoteId = rt._id,
                            subjectId = rt.subjectId,
                            title = rt.title,
                            dueAt = rt.dueAt,
                            priority = rt.priority,
                            estimatedMin = rt.estimatedMin,
                            status = rt.status,
                            completedAt = existing?.completedAt,
                            isSynced = true
                        )
                    )
                }
            }
        }

        val unsyncedSessions = studySessionDao.getUnsyncedSessions()
        for (s in unsyncedSessions) {
            runItemSync {
                val req = SessionRequest(
                    subjectId = s.subjectId,
                    taskId = s.taskId,
                    date = s.date,
                    startMin = s.startMin,
                    durationMin = s.durationMin,
                    goal = s.goal,
                    done = s.done
                )
                if (s.remoteId != null) {
                    apiService.updateSession(s.remoteId, req)
                    studySessionDao.update(s.copy(isSynced = true))
                } else {
                    val res = apiService.createSession(req)
                    studySessionDao.insert(s.copy(localId = s.localId, remoteId = res._id, isSynced = true))
                }
            }
        }

        runItemSync {
            val remoteSessions = apiService.getSchedules().sessions
            val syncedSessions = mutableListOf<StudySessionEntity>()
            for (rs in remoteSessions) {
                val existing = studySessionDao.getSessionByRemoteId(rs._id)
                if (existing == null || existing.isSynced) {
                    val entity = dtoToEntity(
                        rs,
                        localId = existing?.localId ?: 0L,
                        fallbackSource = if (rs.planId != null) "ai" else (existing?.source ?: "manual")
                    )
                    val insertedId = studySessionDao.insert(entity)
                    syncedSessions += entity.copy(localId = if (entity.localId > 0) entity.localId else insertedId)
                }
            }
            studyReminderScheduler?.rescheduleAll(studySessionDao.getAllSessionsOnce())
        }
    }`;

code = code.replace(oldFunc, newFunc);
fs.writeFileSync(file, code);
