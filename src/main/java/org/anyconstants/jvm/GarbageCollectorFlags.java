// Generated from org/anyconstants/jvm/GarbageCollectorFlags.tsv by anyconstants generator. Do not edit.
package org.anyconstants.jvm;

public final class GarbageCollectorFlags {
    private GarbageCollectorFlags() {}

    public static final String USE_SERIAL_GC = "-XX:+UseSerialGC";
    public static final String USE_PARALLEL_GC = "-XX:+UseParallelGC";
    public static final String USE_G1GC = "-XX:+UseG1GC";
    public static final String USE_ZGC = "-XX:+UseZGC";
    public static final String USE_SHENANDOAH_GC = "-XX:+UseShenandoahGC";
    public static final String USE_EPSILON_GC = "-XX:+UseEpsilonGC";
    public static final String USE_CONCURRENT_MARK_SWEEP_GC = "-XX:+UseConcMarkSweepGC";
    public static final String USE_PAR_NEW_GC = "-XX:+UseParNewGC";
    public static final String MAX_GC_PAUSE_MILLIS = "-XX:MaxGCPauseMillis=";
    public static final String PARALLEL_GC_THREADS = "-XX:ParallelGCThreads=";
    public static final String CONC_GC_THREADS = "-XX:ConcGCThreads=";
    public static final String NEW_RATIO = "-XX:NewRatio=";
    public static final String SURVIVOR_RATIO = "-XX:SurvivorRatio=";
    public static final String TARGET_SURVIVOR_RATIO = "-XX:TargetSurvivorRatio=";
    public static final String MAX_TENURING_THRESHOLD = "-XX:MaxTenuringThreshold=";
    public static final String INITIAL_SURVIVOR_RATIO = "-XX:InitialSurvivorRatio=";
    public static final String DISABLE_EXPLICIT_GC = "-XX:+DisableExplicitGC";
    public static final String SCAVENGE_BEFORE_FULL_GC = "-XX:+ScavengeBeforeFullGC";
    public static final String USE_ADAPTIVE_SIZE_POLICY = "-XX:+UseAdaptiveSizePolicy";
    public static final String G1_HEAP_REGION_SIZE = "-XX:G1HeapRegionSize=";
    public static final String G1_NEW_SIZE_PERCENT = "-XX:G1NewSizePercent=";
    public static final String G1_MAX_NEW_SIZE_PERCENT = "-XX:G1MaxNewSizePercent=";
    public static final String G1_RESERVE_PERCENT = "-XX:G1ReservePercent=";
    public static final String G1_HEAP_WASTE_PERCENT = "-XX:G1HeapWastePercent=";
    public static final String G1_MIXED_GC_COUNT_TARGET = "-XX:G1MixedGCCountTarget=";
    public static final String G1_MIXED_GC_LIVE_THRESHOLD_PERCENT = "-XX:G1MixedGCLiveThresholdPercent=";
    public static final String G1_OLD_CSET_REGION_THRESHOLD_PERCENT = "-XX:G1OldCSetRegionThresholdPercent=";
    public static final String G1_CONC_REFINEMENT_THREADS = "-XX:G1ConcRefinementThreads=";
    public static final String G1_IHOP = "-XX:G1IHOP=";
    public static final String INITIATING_HEAP_OCCUPANCY_PERCENT = "-XX:InitiatingHeapOccupancyPercent=";
    public static final String G1_PERIODIC_GC_INTERVAL = "-XX:G1PeriodicGCInterval=";
    public static final String G1_USE_ADAPTIVE_IHOP = "-XX:+G1UseAdaptiveIHOP";
    public static final String Z_COLLECTION_INTERVAL = "-XX:ZCollectionInterval=";
    public static final String Z_UNCOMMIT_DELAY = "-XX:ZUncommitDelay=";
    public static final String Z_FRAGMENTATION_LIMIT = "-XX:ZFragmentationLimit=";
    public static final String Z_GENERATIONAL = "-XX:+ZGenerational";
    public static final String SHENANDOAH_GC_MODE = "-XX:ShenandoahGCMode=";
    public static final String SHENANDOAH_GC_HEURISTICS = "-XX:ShenandoahGCHeuristics=";
    public static final String SHENANDOAH_FREE_THRESHOLD = "-XX:ShenandoahFreeThreshold=";
    public static final String GC_TIME_RATIO = "-XX:GCTimeRatio=";
    public static final String EXPLICIT_GC_INVOKES_CONCURRENT = "-XX:+ExplicitGCInvokesConcurrent";
    public static final String USE_STRING_DEDUPLICATION = "-XX:+UseStringDeduplication";
    public static final String USE_G1_GC = "-XX:+UseG1GC";
    public static final String USE_Z_GC = "-XX:+UseZGC";
    public static final String USE_CONC_MARK_SWEEP_GC = "-XX:+UseConcMarkSweepGC";
}
