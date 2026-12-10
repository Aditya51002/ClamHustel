const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/core/offline/OfflineSyncCoordinator.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  `        } catch (http: HttpException) {
            val code = http.code()
            // Drop permanently rejected client mutations (4xx except 408/429) so outbox doesn't deadlock
            val permanentClientFailure = code in 400..499 && code != 408 && code != 429
            if (permanentClientFailure) {
                logWarn("Dropping unrecoverable outbox op \${op.opType} (HTTP $code)")
                OpOutcome(completed = true)
            } else {
                OpOutcome(completed = false, error = "HTTP $code")
            }
        } catch (err: Exception) {
            OpOutcome(completed = false, error = err.localizedMessage)
        }`,
  `        } catch (http: HttpException) {
            val code = http.code()
            if (code == 401) {
                throw http // Bubble up 401 to stop the sync and trigger token refresh
            }
            if (code in listOf(400, 404, 409)) {
                // If it's a conflict or not found, we don't automatically drop it anymore, 
                // unless we can prove it's "already done". For now we keep it as FAILED.
                // 409 MISSED or 400 OVERLAP_ERROR could mean already done, but the UI should handle Retry/Discard.
                return OpOutcome(completed = false, error = "HTTP $code")
            }
            if (code in 400..499 && code != 408 && code != 429) {
                return OpOutcome(completed = false, error = "HTTP $code") // Keep as FAILED
            }
            // 408, 429, 5xx, network -> retry
            return OpOutcome(completed = false, error = "HTTP $code")
        } catch (err: Exception) {
            return OpOutcome(completed = false, error = err.localizedMessage)
        }`
);

fs.writeFileSync(file, code);
