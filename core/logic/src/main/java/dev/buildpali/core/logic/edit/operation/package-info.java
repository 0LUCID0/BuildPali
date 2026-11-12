/**
 * Package <code>dev.buildpali.core.logic.edit.operation</code>.
 *
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.edit.operation.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AsyncEditSession}</strong> - Async edit session that buffers block changes and submits them as optimized batches to the BatchQueue.   This provides a high-level API for async world editi...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setBufferSize()</code>, <code>setPriority()</code>, <code>setChunkBatching()</code>, <code>getSourceId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BaseOperation}</strong> - Convenience base class for operations that track step counts.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getEstimatedWork()</code>, <code>isComplete()</code>, <code>step()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BatchProcessor}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>processBatch()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BatchProgressFeedbackHelper}</strong> - Handles actionbar and scoreboard progress reporting via reflection for BatchQueue.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>sendActionBar()</code>, <code>formatProgressMessage()</code>, <code>formatEta()</code>, <code>extractUuid()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BatchQueueImpl}</strong> - High-performance asynchronous batch operation queue. Handles concurrency scheduling, tick-time slicing, rate limiting, and block mutation.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>submit()</code>, <code>cancelAllForSource()</code>, <code>stopAllForSource()</code>, <code>cancelBatch()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BatchQueueMetrics}</strong> - Collects metrics for batch queue operations. Compatible with Prometheus/Grafana monitoring systems.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>totalBatchesSubmitted</code>, <code>totalBatchesCompleted</code>, <code>totalBatchesCancelled</code>, <code>totalBatchesFailed</code></li>
 *       <li><strong>Key Methods:</strong> <code>recordBatchSubmitted()</code>, <code>recordBatchStarted()</code>, <code>recordBatchCompleted()</code>, <code>recordBatchCancelled()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BatchStatsTracker}</strong> - Tracks batch throughput metrics, per-source statistics, and global running average blocks-per-second.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getGlobalAverageBps()</code>, <code>updateGlobalBps()</code>, <code>incrementQueued()</code>, <code>decrementQueued()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ChunkBatcher}</strong> - Groups block changes by chunk for optimal batch processing. This improves cache locality and reduces chunk loading overhead.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>equals()</code>, <code>hashCode()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CompressedBatchOperation}</strong> - Compresses batch operations to reduce memory usage. Uses palette deduplication, run-length + coordinate-delta encoding, and pure-Java LZ4 compression.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>compress()</code>, <code>getBatchId()</code>, <code>getBlockCount()</code>, <code>getPriority()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HistoryAwareBatchQueue}</strong> - 히스토리 추적 기능을 제공하는 BatchQueue 확장 클래스. 블록 변경 사항을 자동으로 기록하여 undo/redo 기능을 지원한다. 변경 사항은 배치 단위가 아닌 소스(명령어) 단위로 추적된다. 이를 통해 취소 시 해당 명령어의 모든 변경 사항을 되돌릴 수 있다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>submit()</code>, <code>cancelAllForSource()</code>, <code>stopAllForSource()</code>, <code>getLastStoppedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NetworkProgressTracker}</strong> - Tracks and broadcasts batch queue progress to network clients. Supports real-time progress updates for UI rendering.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>currentBatchId</code>, <code>completedBlocks</code>, <code>totalBlocks</code>, <code>sourceId</code></li>
 *       <li><strong>Key Methods:</strong> <code>registerListener()</code>, <code>unregisterListener()</code>, <code>updateProgress()</code>, <code>getSnapshot()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ObjectPool}</strong> - Object pool for frequently created objects to reduce GC pressure. Thread-safe with bounded size.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>positionArraysPooled</code>, <code>intArraysPooled</code>, <code>hits</code>, <code>misses</code></li>
 *       <li><strong>Key Methods:</strong> <code>getPositionArray()</code>, <code>returnPositionArray()</code>, <code>getIntArray()</code>, <code>returnIntArray()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OperationContextInternal}</strong> - Internal extension of OperationContext exposing the CancellationToken.
 *   </li>
 *   <li><strong>{@link OperationExecutorImpl}</strong> - SPI implementation of OperationExecutor. Executes operations with async support and progress tracking.
 *   </li>
 *   <li><strong>{@link PerformanceMonitor}</strong> - Performance monitor for tracking block placement metrics. Provides real-time and historical performance data.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>usedBytes</code>, <code>totalBytes</code>, <code>maxBytes</code>, <code>deltaBytes</code></li>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>recordBatch()</code>, <code>getAverageBlocksPerSecond()</code>, <code>getETA()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PersistentBatchQueue}</strong> - Provides persistence for batch queue state across server restarts. Saves pending batches to disk and restores them on startup.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>persistedBatches</code>, <code>totalBlocks</code>, <code>persistencePath</code></li>
 *       <li><strong>Key Methods:</strong> <code>submit()</code>, <code>saveQueue()</code>, <code>restoreQueue()</code>, <code>clearPersistence()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ProgressTracker}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>updateProgress()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link QueueManager}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>enqueue()</code>, <code>dequeue()</code>, <code>getQueueSize()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SimpleBatchOperation}</strong> - Simple implementation of BatchOperation for grouping block changes.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBatchId()</code>, <code>getBlockCount()</code>, <code>getPriority()</code>, <code>isCancelled()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.edit.operation;