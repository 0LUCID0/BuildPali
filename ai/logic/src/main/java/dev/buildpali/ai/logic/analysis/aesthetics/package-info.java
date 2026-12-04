/**
 * Measures a build's visual quality from voxels alone (wall depth, opening ratio and rhythm, and similar) without a target style.
 *
 * Reports what is off and by how much; it never prescribes blocks or shapes. Criteria are tunable per request.
 * Entry points: {@link dev.buildpali.ai.logic.analysis.aesthetics.AestheticEvaluator},
 * {@link dev.buildpali.ai.logic.analysis.aesthetics.AestheticCriteria}, {@link dev.buildpali.ai.logic.analysis.aesthetics.AestheticReport}.
 */
package dev.buildpali.ai.logic.analysis.aesthetics;
