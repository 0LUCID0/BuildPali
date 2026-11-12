/**
 * Package <code>dev.buildpali.ai.logic.tools</code>.
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>하드코딩 0을 실현하기 위해 LLM에게 제공되는 자율 에이전트 도구(Agent Tools) 세트를 정의합니다.
 * 지형 질의, 절차적 대지 조각, 표면 도색 규칙, 복셀 채우기/비우기, 기하학적 조형, 개별 디테일 블록 배치를 아우릅니다.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link dev.buildpali.ai.logic.tools.AgentTool}</strong> - LLM 도구 인터페이스.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>name()</code>, <code>description()</code>, <code>execute(args, ctx)</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link dev.buildpali.ai.logic.tools.SculptTerrainTool}</strong> - LLM 파라미터 기반 대지 조각 도구.</li>
 *   <li><strong>{@link dev.buildpali.ai.logic.tools.PaintSurfaceTool}</strong> - 지질 도색 규칙 도구.</li>
 *   <li><strong>{@link dev.buildpali.ai.logic.tools.QueryHeightmapTool}</strong> - 3D 고도 및 경사도 스캔 도구.</li>
 *   <li><strong>{@link dev.buildpali.ai.logic.tools.FillCuboidTool}</strong> - 복셀 채우기 및 공동화 도구.</li>
 *   <li><strong>{@link dev.buildpali.ai.logic.tools.BuildShapeTool}</strong> - 3D 기하학 조형 도구.</li>
 *   <li><strong>{@link dev.buildpali.ai.logic.tools.PlaceBlocksTool}</strong> - 세부 디테일 블록 정밀 배치 도구.</li>
 *   <li><strong>{@link dev.buildpali.ai.logic.tools.ToolRegistry}</strong> - 도구 등록 및 LLM 프롬프트 가이드 생성기.</li>
 * </ul>
 */
package dev.buildpali.ai.logic.tools;
