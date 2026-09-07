/**
 * Package <code>dev.buildpali.ai.logic.pipeline</code>.
 *
 *
 * <h2>🧭 Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2>📦 Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.pipeline.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AbstractBuildModule}</strong> - 기본 모듈 구현 베이스: 프롬프트 로더 사용, 명령은 LLM이 추출한 그대로 통과시킴. 산출 아티팩트는 기본 단일 키("&lt;id&gt;.summary")로 응답 첫 줄을 노트로 저장.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildSystemPrompt()</code>, <code>buildUserPrompt()</code>, <code>parseResponse()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildContext}</strong> - 모듈 실행에 필요한 환경 정보. 빌더 패턴 사용.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>goal()</code>, <code>subGoal()</code>, <code>playerName()</code>, <code>localeCode()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildModule}</strong> - 한 가지 건축 작업(예: 도로 배치, 건물 외벽)을 담당하는 모듈.
 *   </li>
 *   <li><strong>{@link BuildPipeline}</strong> - 모듈 시퀀스를 LLM과 함께 실행하는 오케스트레이터. 각 모듈의 산출 아티팩트는 다음 모듈의 BuildContext에 자동으로 누적된다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>results</code>, <code>commands</code>, <code>artifacts</code>, <code>cancelled</code></li>
 *       <li><strong>Key Methods:</strong> <code>onModuleStart()</code>, <code>onModuleEnd()</code>, <code>onError()</code>, <code>modules()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ChatFn}</strong> - 플랫폼 어댑터가 제공하는 LLM 호출 콜백. logic 모듈은 Minecraft/Fabric 의존성 없이 이 인터페이스로 LLM을 부른다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>rawResponse</code>, <code>extractedCommands</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModuleArtifact}</strong> - 모듈 간 전달되는 산출물(예: RoadNetwork, PlotLayout).  현재 구현은 단순 키-값 맵으로 충분하며, 향후 강타입 서브클래스로 확장 가능하다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>type()</code>, <code>data()</code>, <code>summary()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModuleInvocation}</strong> - 계획에 들어 있는 단일 모듈 호출 항목.  moduleId는 ModuleRegistry의 등록 ID를 가리키며, subGoal은 해당 단계에서 LLM에 전달할 보조 목표 텍스트다. 신/구 PlanState NBT 모두 이 모델로 읽어들일 수 있도록 단순한 POJO로 유지한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>moduleId()</code>, <code>subGoal()</code>, <code>encode()</code>, <code>decode()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModuleRegistry}</strong> - 기본 모듈을 보유하는 정적 등록소. 외부 확장(SPI/플러그인)도 register로 추가 가능.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>registerDefaults()</code>, <code>register()</code>, <code>get()</code>, <code>all()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModuleResult}</strong> - 모듈 실행 결과: 실행할 명령 목록 + 다음 모듈에 넘길 아티팩트 + 메모/주석.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>moduleId()</code>, <code>commands()</code>, <code>artifacts()</code>, <code>notes()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PipelinePresets}</strong> - 시나리오별 모듈 조합. 기본 프리셋: house, tower, garden, road, redstone, village, city, complex.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>define()</code>, <code>get()</code>, <code>names()</code>, <code>resolve()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PromptLoader}</strong> - 모듈 프롬프트 로딩.  우선순위(높→낮):    런타임 in-memory override (#overridePrompt(String, String))   외부 디렉토리(보통  /buildpali/ai/prompts/&lt;id&gt;.md)   클래스패스 리소스 /ai/prompt...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>overridePrompt()</code>, <code>setOverrideDir()</code>, <code>getOverrideDir()</code>, <code>reload()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.pipeline;