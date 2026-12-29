package dev.buildpali.api.object.classify;

/** Divides a scanned box of blocks into objects: trees one by one, and what else stands there. */
public interface ObjectClassifier {

    /** The objects in {@code scene}; the same scene always gives the same answer. Safe to call off the server thread. */
    ObjectScan classify(ObjectScene scene);
}
