/**
 * The rule classifier behind {@code /bp object scan}: ground set aside, trees taken one by one, the rest by contact.
 *
 * <p>Boundary: pure rules over an {@link dev.buildpali.api.object.classify.ObjectScene}; it reads no world and calls no
 * model, so it works without the ai module. Reading the world and registering objects is the platform module's work.
 * Entry: {@link dev.buildpali.core.logic.object.classify.RuleObjectClassifier}.
 */
package dev.buildpali.core.logic.object.classify;
