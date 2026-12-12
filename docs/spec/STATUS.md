# 명세 상태

> `./gradlew specStatus`가 만든 파일입니다(테스트·하네스가 끝날 때마다 `specVerify`가 다시 만듭니다). 손으로 고치지 마세요. 규칙은 AGENT.md "Docs".
> 만든 시각: 2026-12-12 18:49 (KST)

| 상태 | 항목 수 | 뜻 |
|---|---|---|
| 실패 | 5 | 증거(테스트·하네스·정적 검사)가 마지막 실행에서 실패 |
| 다시 확인 | 133 | 확인한 뒤 관련 코드의 내용이 바뀜 |
| 기록 없음 | 255 | 아직 확인 기록이 없음(증거가 확인 뒤 다시 통과하지 않았거나, 수동 항목은 specConfirm 전) |
| 정상 | 229 | 확인한 내용 그대로 |

## 명세 원본별 검증 상태

원본 문서의 명세 표에서 동작과 증거를 수정합니다. 아래 수치는 각 명세의 최근 검증 기록을 집계한 값입니다.

| 원본 문서 | 항목 수 | 실패 | 다시 확인 | 기록 없음 | 정상 |
|---|---:|---:|---:|---:|---:|
| [`docs/FEATURES.md`](../../docs/FEATURES.md) | 137 | 0 | 65 | 1 | 71 |
| [`docs/guides/gui-development/GUI_SCREEN_SPEC.md`](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md) | 216 | 0 | 13 | 162 | 41 |
| [`docs/spec/USER_OPERATIONS.md`](../../docs/spec/USER_OPERATIONS.md) | 269 | 5 | 55 | 92 | 117 |

## 실패

| ID | 서술 | 증거 | 확인 | 코드 변경 | 문서 |
|---|---|---|---|---|---|
| CMD-PERM-02 | 블록 엔티티 데이터는 블록 엔티티 종류별 키 허용 목록을 거쳐 쓰인다. 목록 밖의 키(모르는 종류는 `id`·이름·`co... | `BlockEntityPolicyTest`, `BlockEntityWriteGateTest`, `blockentity.policy_paths_actors` | - | 2026-12-12 15:10 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L20) |
| CMD-PERM-03 | 허용된 키의 값도 검사한다: 텍스트 컴포넌트(표지판 글자, 이름, 책 쪽; JSON 문자열과 컴파운드 둘 다)의 클릭 동... | `BlockEntityPolicyTest`, `blockentity.policy_paths_actors` | - | 2026-12-12 15:10 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L21) |
| CMD-PERM-04 | 정책은 행위자 단위다: 노드가 있는 플레이어는 그대로 쓰고, 노드가 없는 플레이어와 AI는 CMD-PERM-02·03을 ... | `BlockEntityPolicyTest`, `blockentity.policy_paths_actors` | - | 2026-12-12 18:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L22) |
| CMD-PERM-05 | 같은 정책이 블록 엔티티를 쓰는 모든 경로에 걸린다: NBT가 붙은 패턴으로 채우기·바꾸기(채팅과 GUI 둘 다, NBT... | `blockentity.policy_paths_actors`, `CommandCaseTest`, `AliasArgsTest` | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L23) |
| CMD-SEED-03 | 패턴·마스크 패키지는 공유되거나 시드 없는 난수(`ThreadLocalRandom`, `Math.random`, 인자 없... | `staticAudit` | 2026-12-12 18:24 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L69) |

## 다시 확인

| ID | 서술 | 증거 | 확인 | 코드 변경 | 문서 |
|---|---|---|---|---|---|
| GUI-04 | 상자 선택 끌기 | `mouse.box_select_drag`, `mouse.box_face_resize` | 2026-12-05 13:17 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L213) |
| SEL-01 | 점 지정과 선택 막대 | `selection.set`, `wand.far_pos1`, `SelectionStorageTest` | 2026-12-07 11:02 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L51) |
| SELG-WAND-02 | 완드를 들고 웅크린 채 허공을 클릭하면 바라보는 먼 블록(기본 256블록, `/bp tool range`로 최대 1024... | `wand.far_pos1` | 2026-12-07 11:02 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L497) |
| ADM-PERM-07 | 클라이언트 에디터는 서버가 보낸 권한 요약에 따라 허용되지 않은 기능을 잠그고, 서버는 접속 중 2초마다 요약을 다시 계... | `ui.permission_lock_gate` | 2026-12-07 12:31 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L701) |
| GS-KEYMAP-04 | 자유 카메라 켜기·끄기, 카메라 위치로 순간이동 / 카메라를 플레이어에게 돌려보내기 | `row.keys.f4_camera_flight` | 2026-12-07 12:31 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L362) |
| GS-KEYMAP-09 | 자유 카메라가 선택 영역을 화면에 담는다 | `row.keys.period_frames_selection` | 2026-12-07 12:31 | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L367) |
| GS-KEYMAP-10 | 선택 해제 | `row.keys.alt_a_deselects` | 2026-12-07 12:31 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L368) |
| GS-KEYMAP-11 | 누르는 동안 정밀 확대 | `row.keys.c_hold_zooms` | 2026-12-07 12:31 | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L369) |
| GS-KEYMAP-12 | 기즈모 잡기 / 밀어내기, 잡는 중 축 고정, Enter로 놓기, Esc로 취소 | `row.keys.g_grab_x_enter` | 2026-12-07 12:31 | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L370) |
| GS-KEYMAP-13 | 격자 맞추기 0.5 → 1 → 2 → 4 순환 | `row.keys.ctrl_g_ctrl_o_cycle` | 2026-12-07 12:31 | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L371) |
| GUI-01 | 기즈모 이동 | `gizmo.drag_move_negative`, `mouse.arrow_moves` | 2026-12-07 12:31 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L210) |
| GUI-10 | 글자 도구 | `tool.text_places_letters`, `ui.text_tool` | 2026-12-07 12:31 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L219) |
| GUI-13 | 능력(손 닿는 거리·노클립·강제 놓기 등) | `capabilities.reach_replace_angel_tinker`, `capabilities.no_clip`, `capabilities.force_place`, `capabilities.phantom`, `capabilities.no_updates`, `capabilities.bulldozer_fastplace` | 2026-12-07 12:31 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L222) |
| GUI-15 | 디스플레이 엔티티 | `display.place_remove_undo`, `display.rotate_selection`, `gizmo.entity_editor_sync`, `EntityGizmoMathTest` | 2026-12-07 12:31 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L224) |
| GUI-20 | 단축키 | `keys.ctrl_c_ctrl_v`, `keys.r_rotates_clipboard`, `BuildPaliKeybindingManagerTest` | 2026-12-07 12:31 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L229) |
| HIS-01 | 되돌리기·다시 하기 | `keys.ctrl_z_undoes`, `history.undo_big_chunk_edit`, `HistoryServiceImplTest` | 2026-12-07 12:31 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L124) |
| CMD-HISTORY-02 | `history undo <auto/block/sel/all> [1~1000]`는 그 종류를 그 횟수만큼 되돌리고, 모르... | `edit.section_fill_undo` | 2026-12-07 13:30 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L289) |
| MP-02 | WorldEdit 패턴 문법 | `pattern.we_state_random_tag`, `SingleBlockPatternTest` | 2026-12-07 13:30 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L136) |
| MP-04 | FAWE 패턴 확장 | `pattern.fawe_linear_offset_typeswap`, `FawePatternSyntaxTest` | 2026-12-07 13:30 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L138) |
| MP-05 | 색·그라디언트 패턴 | `edit.gradient_and_scatter`, `GradientPatternTest`, `ColorPatternTest` | 2026-12-07 13:30 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L139) |
| NF-03 | 모든 편집을 되돌릴 수 있음 | `history.undo_big_chunk_edit`, `edit.section_fill_undo` | 2026-12-07 13:30 | 2026-12-12 15:10 | [docs/FEATURES.md](../../docs/FEATURES.md#L272) |
| REG-11 | 큰 편집의 섹션 단위 쓰기 | `edit.section_fill`, `edit.section_fill_undo`, `SectionRunsTest` | 2026-12-07 13:30 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L76) |
| AI-02 | 로컬·원격 모델 설정과 키 저장 | `settings.ai_provider_key`, `gen.ai_llm_watchtower` | 2026-12-07 14:20 | 2026-12-09 23:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L240) |
| NF-09 | AI 키 저장과 로컬 모델 우선 | `settings.ai_provider_key` | 2026-12-07 14:20 | 2026-12-11 21:12 | [docs/FEATURES.md](../../docs/FEATURES.md#L278) |
| BR-01 | 구·원기둥 브러시 | `brush.sphere`, `BrushSystemTest` | 2026-12-07 14:32 | 2026-12-12 14:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L147) |
| BR-05 | 칠하기·덮어쓰기 | `brush.paint`, `brush.replace_mask` | 2026-12-07 14:32 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L151) |
| BR-11 | 브러시 크기·마스크·변환·저장 | `brush.scroll_size`, `brush.transform_and_smask`, `brush.save_load`, `BrushTransformTest` | 2026-12-07 14:32 | 2026-12-09 23:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L157) |
| BRG-CLIP-01 | 클립보드 브러시는 클립보드를 그 가운데가 클릭한 블록에 오도록 붙여 넣는다 | `brush.gravity_clipboard_fall` | 2026-12-07 14:32 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L633) |
| CLG-SCHEM-01 | `/bp schem save <이름>`으로 저장한 클립보드는 클립보드를 비운 뒤에도 `/bp schem load <이름>... | `schem.cli_roundtrip` | 2026-12-07 14:32 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L605) |
| CMD-HISTORY-01 | `history undo`/`redo`는 마지막 작업(선택 영역 변경 또는 블록 편집)을 되돌리고, 편집이 아직 돌거나 ... | `history.undo_big_chunk_edit`, `HistoryServiceImplTest` | 2026-12-07 14:32 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L288) |
| CMD-SCHEM-02 | 3D I/O 모듈이 있으면 `schem load`가 `.schem` `.schematic` `.litematic`도 읽는다 | `schem.reads_litematic`, `schem.worldedit_interop` | 2026-12-07 14:32 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L372) |
| HIS-03 | 기록 목록·찾기·시점 이동 | `history.list_find`, `history.timeline_jump` | 2026-12-07 14:32 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L126) |
| CMD-SELECTION-03 | `selection pos1`/`pos2`는 인자가 없으면 플레이어 위치, `<x> <y> <z>`가 있으면 그 좌표를 ... | `sel.trim_to_blocks` | 2026-12-07 14:39 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L45) |
| CMD-SELECTION-07 | `selection expand`/`contract`/`shift <양> [방향]`: 방향은 up/down/north/s... | `selection.expand`, `SelectionExpandContractTest` | 2026-12-07 14:39 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L48) |
| GUI-08 | 대칭 | `tool.symmetry_mirrors_shape`, `tool.symmetry_rotate4` | 2026-12-07 14:39 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L217) |
| GUI-09 | 경로 도구 | `tool.path_curve` | 2026-12-07 14:39 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L218) |
| SEL-03 | 선택 늘리기·줄이기·밀기 | `selection.expand`, `sel.trim_to_blocks` | 2026-12-07 14:39 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L53) |
| SEL-08 | 마술 선택(같은 블록 이어 고르기) | `selection.magic_select_exact` | 2026-12-07 14:39 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L58) |
| TL-01 | 나무·나무 지우기 도구 | `tool.tree`, `tool.deltree_click` | 2026-12-07 14:39 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L164) |
| TL-02 | 원거리 막대·원거리 놓기 | `tool.lrbuild_far_right`, `tool.lrbuild_far_left` | 2026-12-07 14:39 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L165) |
| TL-03 | 상태 순환·정보·대체 | `tool.cycler_click`, `tool.repl_pick_and_place` | 2026-12-07 14:39 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L166) |
| TL-06 | 슈퍼곡괭이 | `tool.superpickaxe_area` | 2026-12-07 14:39 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L169) |
| GS-ENT-02 | 월드에서 엔티티를 고르면 '엔티티 편집' 창 하나가 열려 그 엔티티와 맞춰지고, Esc로 차례로 풀린다 | `gizmo.entity_editor_sync` | 2026-12-07 14:44 | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L658) |
| SELG-POS-02 | `/bp selection pos1 <x> <y> <z>`/`pos2 …`는 입력한 정수 좌표를 그 점으로 정하고, 입력... | `chat.pos_feedback_order` | 2026-12-07 14:44 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L500) |
| CMD-PAT-03 | 패턴은 `clipboard()`(오프셋 인자 가능), `existing()`(지금 블록 유지), `hand()`, `bi... | `MaskPatternSyntaxTest`, `pattern.fawe_shade_biome_radius` | 2026-12-07 15:27 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L328) |
| GUI-11 | 바이옴 칠하기 | `tool.biome_paint_undo`, `biome.panel_picks_biome`, `BiomeAutocompleteTest` | 2026-12-07 16:39 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L220) |
| GUI-16 | NBT 편집기 | `nbt.editor_roundtrip`, `ItemPropertyValidatorTest` | 2026-12-07 16:39 | 2026-12-12 15:10 | [docs/FEATURES.md](../../docs/FEATURES.md#L225) |
| GUI-21 | 도킹 창·패널·화면 크기 대응 | `ui.every_panel_and_modal_opens`, `ui.window_stack_and_escape`, `ui.permission_lock_gate`, `ui.tutorial_parts_and_callout`, `ui.responsive_and_viewport_bar`, `DockLayoutStoreTest`, `DockZoneManagerTest`, `ResponsiveLayoutMathTest`, `ImGuiLayoutStateTest`, `ImGuiWindowManagerTest`, `EditorScreenIdTest`, `ClientPermissionStoreTest`, `EditorTutorialManagerTest`, `BasicMaskChipCodecTest`, `ActivitySidebarLayoutCalculatorTest`, `RightActivityTest`, `EditorGuiScaleTest`, `FocusManagerTest` | 2026-12-07 16:39 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L230) |
| GUI-22 | 작업 모니터·설정 | `jobs.monitor_live`, `settings.pages_apply`, `ToastQueueTest`, `ToastNotificationManagerTest`, `EditorStyleTest`, `AiProjectManagerTest` | 2026-12-07 16:39 | 2026-12-09 23:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L231) |
| GS-KEYMAP-01 | 명령 팔레트를 열고 Esc로 닫는다 | `row.keys.palette_open_close` | 2026-12-07 16:51 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L359) |
| GS-KEYMAP-05 | 단축키 표를 열고 닫는다 | `row.keys.f1_key_sheet` | 2026-12-07 16:51 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L363) |
| CLIP-03 | 블록 상태 보존(방향·반 블록) | `state.rotate_all_properties`, `state.flip_y_slab` | 2026-12-07 17:07 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L100) |
| GS-FIRST-08 | 튜토리얼은 언제나 건너뛸 수 있다(Esc로 닫힘) | `ui.tutorial_parts_and_callout` | 2026-12-07 17:07 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L547) |
| GS-FIRST-10 | 튜토리얼은 따로 화면을 띄우지 않고 실제 에디터 안에서 진행 중인 단계의 자리를 강조하고 화면 안의 말풍선으로 할 일을 ... | `ui.tutorial_parts_and_callout` | 2026-12-07 17:07 | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L549) |
| GS-VIEW-02 | 시점 탭을 누르면 그 시점으로 간다(편집 카메라가 켜져 있으면 카메라, 아니면 플레이어가 같은 자리·방향으로 이동) | `views.saved_view_round_trip` | 2026-12-07 17:07 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L678) |
| GUI-02 | 기즈모 회전·뒤집기 | `gizmo.ring_rotate`, `gizmo.rotate_inplace`, `gizmo.flip_inplace` | 2026-12-07 17:07 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L211) |
| GUI-03 | 면 밀어내기·깎기 | `gizmo.extrude_out`, `gizmo.extrude_carve`, `mouse.face_extrudes` | 2026-12-07 17:07 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L212) |
| NF-06 | 편집 속도(WorldEdit·FAWE 비교 측정) | `BenchmarkHarnessTest` | 2026-12-07 17:30 | 2026-12-12 14:34 | [docs/FEATURES.md](../../docs/FEATURES.md#L275) |
| GS-LAYOUT-11 | 우측 활동 패널(살펴보기·라이브러리·월드와 작업·AI 탭)에는 분할·반대쪽 도크 이동·떼어 내 띄우기가 없고, 사용자가 ... | `ui.side_buttons_follow_docks`, `ui.activities_cover_panels` | 2026-12-07 17:43 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L170) |
| SEL-09 | 올가미·자유 선택 | `selection.freehand_paint`, `selection.lasso_triangle` | 2026-12-07 17:43 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L59) |
| TL-04 | 쌓기 도구 | `tool.stacker` | 2026-12-07 17:43 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L167) |
| TL-07 | 도구 범위·추적 마스크 | `tool.range_tracemask` | 2026-12-07 17:43 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L170) |
| ADM-PERM-01 | 권한 모드가 노드에 허용이나 거부를 답하면 OP 레벨과 상관없이 그 답을 따른다(거부한 노드는 OP에게도 거부) | `permissions.mod_answers_decide` | 2026-12-07 20:12 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L690) |
| ADM-PERM-04 | `permissions.csv`에서 바꾼 노드는 권한 모드에게 새 이름으로 묻고, 그 답이 허용/거부를 정한다 | `permissions.mod_answers_decide` | 2026-12-07 20:12 | 2026-12-09 23:46 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L698) |
| CLG-APPLY-01 | `/bp clip apply hollow [두께]`는 클립보드에서 바깥 껍질(두께만큼)만 남기고 안쪽을 비운다 | `clipboard.apply_hollow` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L598) |
| CLG-APPLY-02 | `/bp clip apply center <패턴>`은 클립보드의 가운데 칸(짝수 축은 두 칸, 최대 8칸)만 패턴으로 바꾼다 | `clipboard.apply_center` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L599) |
| CLG-ROT-01 | `/bp clip rotate <각도> [x/y/z]`는 지정 축(기본 Y축)으로 클립보드를 돌리며, 90도 단위면 크기... | `clipboard.rotate`, `ClipboardTransformTest` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L574) |
| CLG-SCALE-01 | `/bp clip scale <0.25~4>`는 클립보드를 가장 가까운 블록 방식으로 늘리거나 줄이고 계단 방향 같은 상... | `clipboard.scale_up` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L577) |
| CLIP-02 | 회전·뒤집기 | `clipboard.rotate`, `ClipboardTransformTest`, `ClipboardAxisRotationTest` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L99) |
| CLIP-04 | 자유 각도 회전·확대 | `clipboard.scale_up`, `ClipboardFreeRotationTest` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L101) |
| CLIP-05 | 지연 복사 | `clip.lazycopy_reads_at_paste` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L102) |
| CMD-CLIP-02 | `clip lazycopy`는 붙여넣는 순간의 원본을 읽는다. 선택 영역이 없거나 너무 크면 거절 | `clip.lazycopy_reads_at_paste` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L208) |
| CMD-CLIP-06 | `clip rotate <-360~360> [x/y/z]`는 클립보드를 지정 축(기본 Y축)으로 돌리고 블록 방향도 돌린다 | `clipboard.rotate`, `clipboard.slots_rotate_axis_flip_paste_opts`, `ClipboardTransformTest` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L221) |
| CMD-CLIP-08 | `clip info`는 블록 수를 알리고, `clip clear`는 클립보드를 비운다 | `clipboard.preview_follows_load` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L222) |
| CMD-EDIT-01 | `edit set <패턴>`은 선택 영역 전체를 패턴으로 채우고, 같은 플레이어의 편집은 보낸 순서대로 적용된다 | `selection.set`, `edit.jobs_apply_in_order` | 2026-12-07 20:12 | 2026-12-12 18:24 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L55) |
| CMD-EDIT-03 | `edit replace <대상> <교체>`는 대상 마스크에 맞는 블록만 바꾸고, 인자가 하나면 공기가 아닌 블록 전부를... | `edit.replace_exact_and_type` | 2026-12-07 20:12 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L62) |
| CMD-EDIT-06 | `edit lay <패턴>`은 각 기둥의 맨 위 블록을 패턴으로 바꾼다 | `fawe.lay_and_recursive` | 2026-12-07 20:12 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L65) |
| CMD-EDIT-08 | `edit walls`는 안쪽을 유지하고 옆 4면, `edit faces`(`we_compat`의 `outline`)는 ... | `selection.walls` | 2026-12-07 20:12 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L79) |
| CMD-EDIT-12 | `edit move <1~1000> [방향]`은 블록을 옮기고 원래 자리는 비운다. 방향 생략 시 me | `selection.move` | 2026-12-07 20:12 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L88) |
| CMD-EDIT-13 | `edit stack <1~100> [방향]`은 선택 영역을 그 방향으로 이어 붙여 반복한다 | `selection.stack` | 2026-12-07 20:12 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L89) |
| CMD-EDIT-14 | `edit clone <1~1000> [방향]`은 원본을 남긴 채 그만큼 떨어진 곳에 복제본을 놓는다 | `selection.clone` | 2026-12-07 20:12 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L90) |
| CMD-EDIT-17 | `edit rotate <-360~360> [x/y/z]`와 `edit flip [방향/me]`은 `clip rotate... | `gizmo.rotate_inplace`, `gizmo.flip_inplace`, `edit.rotate_flip_and_box_override` | 2026-12-07 20:12 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L98) |
| CMD-MASK-01 | `mask set <마스크>`는 내 모든 선택 영역 편집에 적용되고 `mask set none`은 해제한다. 틀린 식은 ... | `mask.gmask_limits_set`, `gen.maze_under_mask`, `MaskPatternSyntaxTest` | 2026-12-07 20:12 | 2026-12-12 18:24 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L172) |
| CMD-MASK-04 | 함수 마스크는 `이름(인자)`로 쓰고 인자가 없어도 `()`가 필요하며, 범위는 `a..b`, 이름 붙인 인자(`size... | `MaskTest`, `mask.we_space_and_surface`, `mask.fawe_adjacent_angle_yaxis` | 2026-12-07 20:12 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L175) |
| CMD-PERM-01 | 명령 카테고리는 등록 시 지정한 권한 노드를 검사한다(예: `edit`은 `buildpali.edit`, `selecti... | `permissions.mod_answers_decide` | 2026-12-07 20:12 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L19) |
| CMD-SYS-FAST-01 | `sys fast`는 인자 없이 켜고 끄고, `on`/`off`로 정한다 | `edit.section_fill`, `jobs.monitor_live` | 2026-12-07 20:12 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L422) |
| GEN-05 | 식으로 바이옴 생성 | `tool.biome_paint_undo` | 2026-12-07 20:12 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L87) |
| GUI-07 | 조각 모드·클릭 바꾸기 | `tools.sculpt_mode`, `tools.click_replace` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L216) |
| MP-01 | WorldEdit 마스크 문법 | `mask.we_offset_gmask`, `mask.we_biome_expr_state`, `MaskTest`, `MaskPatternSyntaxTest` | 2026-12-07 20:12 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L135) |
| MP-03 | FAWE 마스크 확장 | `mask.fawe_adjacent_angle_yaxis`, `FaweMaskSyntaxTest` | 2026-12-07 20:12 | 2026-12-12 18:24 | [docs/FEATURES.md](../../docs/FEATURES.md#L137) |
| REG-01 | 채우기·바꾸기 | `selection.set`, `edit.replace_exact_and_type`, `EditSessionImplTest` | 2026-12-07 20:12 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L66) |
| REG-02 | 벽·면·외곽선 | `selection.walls` | 2026-12-07 20:12 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L67) |
| REG-04 | 쌓기·옮기기 | `selection.stack`, `selection.move` | 2026-12-07 20:12 | 2026-12-12 14:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L69) |
| REG-08 | 속 비우기 | `clipboard.apply_hollow` | 2026-12-07 20:12 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L73) |
| SEL-02 | 선택 모양(직육면체·다각형·타원체·구·원기둥·볼록) | `selection.lasso_triangle`, `PolygonRegionTest` | 2026-12-07 20:12 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L52) |
| SELG-POLY-01 | `/bp selection lasso finish <minY> <maxY>`로 확정한 다각형(또는 편집기 올가미)이 선택... | `selection.lasso_triangle` | 2026-12-07 20:12 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L527) |
| UT-06 | 몹·엔티티 지우기 | `entities.panel_ops` | 2026-12-07 20:12 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L181) |
| UT-08 | 바이옴 목록·정보·설정 | `tool.biome` | 2026-12-07 20:12 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L183) |
| BRG-USE-01 | `/bp tool brush …`는 손에 든 아이템에 브러시를 걸고, 그 아이템으로 블록을 우클릭하면 그 자리에 브러시가... | `brush.save_load` | 2026-12-07 22:40 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L622) |
| CMD-EDIT-21 | `edit snowsmooth [반복 1~10] [최대적재 0~8]`은 눈 층 높이를 고른다 | `edit.snowsmooth`, `SnowSmootherTest` | 2026-12-07 22:40 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L107) |
| CMD-EDIT-23 | `edit update`(=`shapes`, `we_compat`의 `fixblocks`)는 블록 연결 모양을, `upd... | `edit.update_shapes` | 2026-12-07 22:40 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L114) |
| CMD-EDIT-25 | `edit regen`은 선택 영역을 월드 시드로 처음 지형으로 되돌린다 | `edit.regen_restores_terrain` | 2026-12-07 22:40 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L116) |
| CMD-HISTORY-SNAPSHOT-01 | `history snapshot save [이름]`은 선택 영역을 블록 상태째 저장하고, `restore [이름]`은 되... | `history.snapshot_keeps_state`, `history.snap_select_restore`, `SnapshotSelectionTest` | 2026-12-07 22:40 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L365) |
| CMD-SELECTION-12 | `selection union`/`intersect`/`subtract`는 지금 선택 영역과 저장된 영역(`selecti... | `selection.union_fills_only_boxes` | 2026-12-07 22:40 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L339) |
| HIS-05 | 스냅샷 | `history.snap_select_restore`, `SnapshotSelectionTest` | 2026-12-07 22:40 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L128) |
| REG-06 | 재생성 | `edit.regen_restores_terrain` | 2026-12-07 22:40 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L71) |
| SEL-07 | 다중 선택(합집합) | `selection.union_fills_only_boxes` | 2026-12-07 22:40 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L57) |
| CMD-SELECTION-10 | `selection ellipsoid <rx ry rz> [at=x,y,z]`는 반지름 1~512로 타원체를 선택한다 | `schem.nbt_keeps_copy_shape` | 2026-12-08 00:36 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L337) |
| HIS-04 | 반경 되돌리기(블록 기록) | `history.rollback_radius`, `BlockHistoryManagerTest` | 2026-12-08 00:36 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L127) |
| REG-07 | 식으로 변형 | `edit.deform_moves_blocks`, `DeformExpressionTest` | 2026-12-08 00:36 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L72) |
| CMD-COORD-01 | 선택 영역이 필요한 편집 명령은 선택 영역이 없으면 실행하지 않고 거절 메시지를 보낸다 | `cmd.refusals_and_sys_answers` | 2026-12-08 01:33 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L201) |
| CMD-EDIT-02 | `/bp edit` 선택 편집 명령(`set`, `replace`, `walls`, `faces`, `center`, `... | `edit.rotate_flip_and_box_override` | 2026-12-08 01:33 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L61) |
| CMD-SYS-01 | `sys info`는 버전, Java, 메모리, 실행 중인 편집 작업을 보여 준다 | `cmd.refusals_and_sys_answers` | 2026-12-08 01:33 | 2026-12-11 23:05 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L308) |
| CMD-SYS-03 | `sys report`는 게임 폴더 `buildpali/reports/report-<날짜시각>.txt`에 진단 보고서를 쓴다 | `sel.toggleeditwand_report` | 2026-12-09 01:15 | 2026-12-11 23:05 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L310) |
| SEL-06 | 선택 해제·편집 막대 끄기 | `sel.toggleeditwand_report` | 2026-12-09 01:15 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L56) |
| SELG-WAND-03 | `/bp selection wand off`로 끈 동안에는 완드 클릭이 선택을 바꾸지 않고, `/bp selection ... | `sel.toggleeditwand_report` | 2026-12-09 01:15 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L498) |
| CMD-NEAR-07 | `near flora/forest/pumpkins`는 중심 위치(생략 시 플레이어, `at=x,y,z` 지원) 주변 반경... | `gen.pumpkins` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L351) |
| CMD-SHAPE-01 | `shape sphere/cylinder(cyl)/cone/pyramid/torus/dome/circle/ellipsoi... | `SelectionAndEnvCommandsTest`, `OptionsSiblingOrderingTest`, `shape.sphere`, `shape.cylinder`, `shape.torus` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L188) |
| CMD-SHAPE-02 | 끝에 `-h`나 `hollow=true`를 붙이면 속이 빈 도형(원은 테두리)이 된다 | `shape.hollow_sphere` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L189) |
| CMD-SHAPE-03 | 모든 도형은 `at=x,y,z` 자리에 놓이고, 없으면 배치 위치(기본 플레이어 위치, `/bp sys placement... | `util.placement_pos1` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L190) |
| GEN-01 | 구·속 빈 구 | `shape.sphere`, `shape.hollow_sphere`, `ShapeBlockResolverTest` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L83) |
| GEN-02 | 원기둥·속 빈 원기둥 | `shape.cylinder` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L84) |
| GEN-06 | 도넛 등 BP 추가 모양 | `shape.torus` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L88) |
| NF-02 | 작업량 한도와 확인 | `util.confirm_over_limit`, `util.timeout_stops_generate` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L271) |
| NF-05 | 무거운 계산은 서버 스레드 밖에서 | `gen.maze_preview_off_thread`, `gen.maze_big_server_ticks` | 2026-12-09 17:10 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L274) |
| SELG-SHAPE-03 | 도형 선택 뒤의 편집은 감싸는 상자가 아니라 도형 안의 블록에만 적용된다 | `gen.maze_in_cylinder_selection` | 2026-12-09 17:10 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L550) |
| TER-03 | 광석 생성 | `gen.ores_in_stone` | 2026-12-09 17:10 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L193) |
| CMD-EDIT-ORES-01 | `edit ores [ground=<마스크>] [mask=] [box=]`는 오버월드 광석을 높이대별 분포대로 `grou... | `gen.ores_in_stone`, `OptionsSiblingOrderingTest` | 2026-12-09 17:14 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L159) |
| CMD-SHAPE-05 | 모든 도형은 `dir=up/down/north/south/east/west/me`로 윗면(원기둥·원뿔·피라미드·돔이 자라... | `ShapeTransformTest`, `OptionsSiblingOrderingTest`, `shape.dir_and_scale` | 2026-12-09 18:53 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L193) |
| CMD-HELP-03 | 등록된 모든 명령에 도움말 항목이 있다 | `help.covers_every_command` | 2026-12-10 03:21 | 2026-12-11 23:05 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L31) |
| CMD-SYS-ALIAS-02 | 별칭의 인자 자리(`{이름:타입=기본값}`)는 부를 때 준 값이나 기본값으로 채운다 | `AliasArgsTest`, `commands.alias_args_one_way` | 2026-12-10 03:21 | 2026-12-12 18:24 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L278) |
| ADM-CFG-04 | 편집 틱 예산 `tickTimeBudgetMs`는 기본 40ms이고 5~45ms로 잘린다. 설정을 아직 읽지 못했을 때의... | `EditTickBudgetConsumersTest`, `EditorSettingsTickBudgetTest` | 2026-12-12 14:18 | 2026-12-12 15:10 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L733) |
| NF-08 | 번역 키 누락 없음(영어·한국어) | `BuildPaliI18nTest`, `GuiLangKeysTest`, `InputExceptionKeysTest` | 2026-12-12 15:17 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L277) |

## 기록 없음

| ID | 서술 | 증거 | 확인 | 코드 변경 | 문서 |
|---|---|---|---|---|---|
| ADM-CFG-02 | 반경 한도는 `maxBrushRadius` 1~128(기본 24), `maxShapeRadius` 1~64(기본 64),... | 수동 | - | 2026-12-12 14:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L731) |
| ADM-LAND-01 | `landProtection`은 기본 꺼져 있고, `buildpali-core.json`이나 `/bp sys config... | 수동 | - | 2026-12-12 14:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L708) |
| ADM-LAND-03 | `buildpali.bypass.protection`이 있는 플레이어의 편집은 땅 보호로 건너뛰지 않는다 | 수동 | - | 2026-12-04 20:55 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L710) |
| ADM-LOG-01 | `-Dbuildpali.log=<영역>:<수준>,…`은 그 영역의 `buildpali-<영역>` 로거를 그 수준으로 올려... | 수동 | - | 2026-10-06 04:19 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L724) |
| ADM-MOD-01 | WorldEdit과 함께 설치하면 WorldEdit이 이미 가진 명령 이름의 BuildPali 별칭은 루트 명령으로 등록... | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L716) |
| ADM-MOD-02 | Litematica가 저장한 `.litematic`을 3D I/O 모듈이 블록 상태와 상자 내용까지 읽는다 | `schem.reads_real_litematic` | - | 2026-10-07 08:52 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L717) |
| ADM-PERM-03 | 위 표의 각 명령 영역은 표의 노드를 표의 기본 OP 레벨로 검사한다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L692) |
| ADM-PERM-06 | 권한 판정은 `bp.perm.cache.ttl_ms`(기본 2000, 최소 100) 동안 캐시되어, 권한 모드에서 바꾼 ... | 수동 | - | 2026-12-04 20:55 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L700) |
| ADM-PERM-08 | 싱글플레이 월드 주인은 치트 설정과 상관없이 OP 레벨 4 이하 노드가 모두 허용되고, 권한 모드가 명시적으로 거부한 노... | 수동 | - | 2026-12-04 20:55 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L702) |
| BRG-BUTCH-01 | 버처 브러시는 클릭한 곳에서 반지름 안의 적대적 몹만 없애고 블록은 바꾸지 않는다 | 수동 | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L646) |
| BRG-CLIP-02 | 클립보드가 없으면 `/bp tool brush clipboard`는 브러시를 걸지 않고 클립보드가 없다고 알린다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L634) |
| BRG-ERO-01 | 침식 브러시(반지름 1~10, 기본 3)는 반지름 안 지형을 깎아 낮춘다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L644) |
| BRG-EXT-01 | 소화 브러시는 반지름 안의 불과 영혼 불만 없앤다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L647) |
| BRG-FILL-01 | 채우기 브러시는 반지름 안 각 열에서 표면 아래로 깊이만큼의 빈 칸을 재료로 채운다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L648) |
| BRG-GRAD-01 | 그래디언트 브러시는 가운데에 블록1, 가장자리로 갈수록 블록2를 놓는다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L642) |
| BRG-HIST-01 | `/bp tool brush history undo`/`redo`는 브러시 설정 변경을 되돌리거나 다시 적용하고, 월드의... | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L656) |
| BRG-HIST-02 | 브러시 설정 기록은 플레이어마다 최근 20개까지 남는다 | 수동 | - | 2026-10-08 20:54 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L657) |
| BRG-INFO-01 | `/bp tool info`는 손에 든 아이템의 브러시 종류, 크기, 재료를 알리고, 브러시가 없으면 그렇다고 알린다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L658) |
| BRG-LINE-01 | 직선 브러시는 첫 클릭에서 아무것도 놓지 않고 시작점을 기억하며, 다음 클릭에서 두 점 사이에 직선을 놓는다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L649) |
| BRG-SIZE-01 | `/bp tool brush size <1~100>`은 손에 든 브러시의 크기만 바꾸고, 브러시가 없으면 아무것도 바꾸지... | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L659) |
| BRG-SMOOTH-01 | 스무스 브러시는 반지름 안 지형 높이를 고르게 다듬는다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L636) |
| BRG-SNOW-01 | 눈 브러시는 반지름 안 드러난 표면 위에 눈 레이어를 놓는다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L650) |
| BRG-SPLAT-01 | 스플래터 브러시는 가운데에서 멀수록 낮은 확률로, 강도(0.1~1.0)에 비례해 블록을 흩뿌린다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L643) |
| BRG-UNDO-01 | 브러시 한 번의 적용은 편집 기록 한 칸으로 남아 `/bp history undo`로 되돌리고 `redo`로 다시 적용할... | 수동 | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L680) |
| BRG-USE-02 | 브러시를 건 아이템으로 허공을 우클릭하면 바라보는 먼 블록에 적용된다 | 수동 | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L623) |
| BRG-USE-03 | 빈손으로 브러시 명령을 쓰면 브러시를 걸지 않고 아이템을 들라고 알린다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L624) |
| CLG-CLEAR-01 | `/bp clip clear`는 현재 클립보드와 붙여넣기 미리보기를 비우고, 클립보드 기록은 그대로 둔다 | 수동 | - | 2026-12-07 20:31 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L584) |
| CLG-COPY-02 | 구·원통·다각형 선택을 복사하면 모양 밖의 칸은 클립보드에 들어가지 않는다 | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L561) |
| CLG-COPY-03 | 선택이 없으면 복사를 거절하고, 선택 부피가 `maxSelectionVolume`을 넘으면 클립보드 한도를 넘는다고 알린다 | 수동 | - | 2026-12-12 14:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L562) |
| CLG-COPY-04 | `/bp clip copy -e`는 선택 안의 엔티티도 담아 붙여넣을 때 같은 상대 위치에 함께 놓는다 | 수동 | - | 2026-12-07 20:31 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L563) |
| CLG-CUT-01 | `/bp clip cut`은 복사한 뒤 선택 안(모양 선택이면 모양 안)의 블록을 공기로 바꾸고, 그 지우기는 되돌릴 수 있다 | 수동 | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L564) |
| CLG-HIST-02 | 기록은 플레이어마다 최근 10개까지이고, `slot <0~9>`는 오래된 것부터 센 번호의 클립보드를 고른다 | 수동 | - | 2026-12-07 20:31 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L591) |
| CLG-HIST-03 | 이전 칸으로 돌아간 뒤 새 클립보드가 생기면 그 뒤의 기록은 버려진다 | 수동 | - | 2026-10-08 20:54 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L592) |
| CLG-INFO-01 | `/bp clip info`는 클립보드의 칸 수를 알리고, 비어 있으면 비어 있다고 알린다 | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L583) |
| CLG-OWN-01 | 클립보드는 플레이어마다 따로 있고 메모리에만 있어 서버를 재시작하면 사라진다 | 수동 | - | 2026-10-08 20:54 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L611) |
| CLG-PASTE-01 | `/bp clip paste`는 클립보드의 가장 작은 모서리를 플레이어가 서 있는 블록에 맞춰 붙여 넣고, 클립보드의 공... | `clipboard.copy_paste`, 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L565) |
| CLG-PASTE-02 | `-a`를 붙이면 클립보드의 공기 칸은 건너뛰어 그 자리의 기존 블록이 남는다 | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L566) |
| CLG-PASTE-03 | 지원되는 옵션으로 실행한 붙여넣기는 편집 기록에 남아 `/bp history undo`로 되돌릴 수 있다 | 수동 | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L567) |
| CLG-PASTE-04 | 클립보드가 비어 있으면 붙여넣기는 아무것도 바꾸지 않고 비어 있다고 알린다 | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L568) |
| CMD-AI-01 | `ai chat/agent/approve/reject/status/reload/reset`으로 AI와 대화하고 제안을 승... | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L447) |
| CMD-AI-02 | `ai plan start/large [force] <goal>`로 계획을 만들고 `refine/finalize/stat... | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L453) |
| CMD-AI-05 | `ai history undo/redo [1~50]`은 AI가 한 작업만 되돌리거나 다시 하고, `list`·`clear... | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L466) |
| CMD-AI-06 | `ai config`는 설정 요약을, `ai config <키> <값>`은 그 설정을 바꾼다 | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L472) |
| CMD-AI-07 | `ai evaluate/colorvariance/analyzetree/strategy status`는 선택 영역 건축물과... | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L478) |
| CMD-CLIP-03 | `clip cut`은 복사한 뒤 원본을 공기로 바꾼다(`-e`, `-b`) | 수동 | - | 2026-12-07 20:31 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L209) |
| CMD-EDIT-05 | `edit naturalize`는 각 기둥의 맨 위를 잔디, 그 아래 2칸을 흙으로 바꾼다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L64) |
| CMD-EDIT-07 | `edit set air`는 대상 영역을 공기로 비운다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L66) |
| CMD-EDIT-10 | `edit line`은 pos1에서 pos2까지 직선을 긋는다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L81) |
| CMD-EDIT-11 | `edit hollow [두께 1~10, 기본 1]`은 겉 두께만 남기고 속을 비운다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L82) |
| CMD-EDIT-15 | move/stack/clone의 `-s`는 선택 영역도 함께 옮기고, move의 `-a`는 선택 영역의 공기를 옮기지 않는다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L91) |
| CMD-EDIT-16 | `edit extrude <-64~64> [방향]`은 그 방향 면을 돌출(양수)하거나 함몰(음수)시킨다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L92) |
| CMD-EDIT-20 | `edit smooth [1~10, 기본 1]`은 지형 표면 높낮이를 그 횟수만큼 고른다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L106) |
| CMD-EDIT-22 | `edit fall`은 선택 영역에서 떠 있는 블록을 기둥마다 아래로 떨어뜨린다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L113) |
| CMD-EDIT-26 | `edit swap <블록1> <블록2>`는 선택 영역에서 두 블록 종류를 맞바꾼다 | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L122) |
| CMD-EDIT-29 | `edit remap form <원형태> <대상형태>`는 각 재질 계열에서 원형태만 같은 계열의 대상형태로 바꾼다. `f... | 수동 | - | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L124) |
| CMD-GEN-08 | `gen generatebiome <바이옴>`은 선택 영역의 바이옴을 바꾸고, `x y z [반경 0~64]`를 주면 그... | 수동 | - | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L271) |
| CMD-GEN-CURVE-01 | `gen curve waypoint [x y z]`는 곡선 점을 더하고, `gen curve run <패턴> [장력 0~... | 수동 | - | 2026-11-13 16:36 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L387) |
| CMD-HELP-05 | 노란색 항목 이름을 누르면 도움말이 열리고, 사용법과 예시의 `[입력]` 줄을 누르면 채팅창에 명령이 들어간다. 그룹에 ... | `help.bare_equals_help`, 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L33) |
| CMD-NEAR-02 | `near fill <패턴> <반경> [깊이] [at=x,y,z]`는 주변 구멍을 채운다 | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L347) |
| CMD-NEAR-05 | `near butcher [반경] [-r] [at=x,y,z]`은 적대적 몹만 없앤다. 반경 생략·0 이하는 128, `... | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L350) |
| CMD-OBJECT-02 | `object list/select/target/next/prev/deselect/info`로 객체를 고르고 정보를 본다 | 수동 | - | 2026-11-13 16:36 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L430) |
| CMD-OBJECT-05 | `object clone [dx dy dz]`는 오프셋만큼 떨어진 곳에 복제한다(생략하면 0 0 0) | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L438) |
| CMD-OBJECT-08 | `object analyze`는 객체의 구조와 연결성을 알려 준다 | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L441) |
| CMD-PAT-02 | 블록·패턴 자리에서 Tab을 누르면 입력한 글자로 거른 블록 목록이 나온다 | 수동 | - | 2026-11-13 16:36 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L322) |
| CMD-SCHEM-03 | `schem list`는 WorldEdit 폴더의 파일도 읽기 전용으로 함께 보여 준다 | 수동 | - | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L373) |
| CMD-SCHEM-06 | `schem formats`는 읽고 쓰는 형식, `schem materials`는 클립보드 재료 목록을 보여 준다 | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L376) |
| CMD-SCHEM-07 | `schem verify start <파일> [at=x,y,z]`는 설계도대로 지었는지 표시한다(3D I/O 모듈) | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L377) |
| CMD-SEED-04 | 확률 마스크 `chance(...)`(`PercentMask`)는 칸의 위치와 편집의 시드로 칸을 고른다. 같은 `see... | `NeighbourReadOrderTest`, `pattern.seed_repeats` | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L70) |
| CMD-SEED-05 | `/bp tool seed <정수>`는 그 플레이어의 브러시 칠하기와 도구 클릭이 쓸 시드를 고정해, 같은 칸에 같은 무... | 수동 | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L71) |
| CMD-SELECTION-04 | `selection pos1 ray`/`pos2 ray`는 256블록 안의 바라보는 블록을 점으로 정하고, 블록이 없으면... | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L46) |
| CMD-SELECTION-05 | `selection info`(`size`)는 선택 영역 정보를 보여 준다 | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L47) |
| CMD-SELECTION-11 | `selection grow [1~64]`는 선택 영역을 이웃 블록으로 넓힌다 | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L338) |
| CMD-SELECTION-13 | `selection expandvert`는 선택 영역을 월드 전체 높이로 늘린다 | 수동 | - | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L340) |
| CMD-SYS-02 | `sys threads`는 스레드 수와 내 대기열을 보기만 하고, 스레드 수를 바꾸는 명령은 없다 | 수동 | - | 2026-12-11 23:05 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L309) |
| CMD-SYS-ALIAS-03 | `sys alias clear`는 확인 안내만 하고, `clear confirm`이어야 모두 지운다 | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L279) |
| CMD-SYS-ALIAS-04 | 기본 명령어 이름은 별칭 이름으로 거절된다 | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L280) |
| CMD-SYS-SPEED-01 | `sys speed`는 현재 속도를 보여 주고, `<0.1~10>`은 걷기·비행 속도를 정하며, `reset`은 1.0으... | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L295) |
| CMD-TOOL-GIVE-01 | `/bp tool give selection`은 설정된 선택 완드(기본 나무 도끼)를 지급한다 | 수동 | - | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L39) |
| CMD-WORLD-CHUNKINFO-01 | `world chunkinfo`는 서 있는 청크의 좌표와 리전 파일을 알려 준다 | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L359) |
| CMD-WORLD-RELIGHT-01 | `world relight`는 선택 없이 현재 차원에서 실행 시점에 로드된 청크를 대상으로 조명을 갱신한다. 작업 중 언... | `world.relight_loaded_scope`, 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L358) |
| GS-ADV-01 | 노클립, 먼 거리 손 닿기, 강제 놓기는 기본 화면의 토글이다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L625) |
| GS-ADV-02 | 블록 업데이트 끄기처럼 월드에 영향이 큰 능력과 단면 보기는 고급이다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L626) |
| GS-AREA-01 | 상단바에는 이동과 열기(팔레트, 열린 창, 도크 접기, 저장한 시점)만 있고 편집 동작 버튼은 없다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L114) |
| GS-AREA-02 | 초기 좌측 도크에는 재료·도구·도구 옵션이 놓인다. 배치 편집에서 선택 작업도 이곳으로 옮길 수 있으며, 선택이 필요한 ... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L115) |
| GS-AREA-03 | 뷰포트 위의 상시 버튼 줄은 뷰포트 선택 바 하나뿐이다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L116) |
| GS-AREA-04 | 선택 영역에 하는 동작(채우기, 비우기, 바꾸기, 속 비우기, 벽, 잘라내기, 복사, 붙여넣기, 선택 해제, 더 보기의 ... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L117) |
| GS-AREA-05 | 우측 도크는 살펴보기와 저장된 것의 관리를 맡는다. 클립보드 회전·반전은 기본적으로 우측 클립보드 패널에 있으며, 전역 ... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L118) |
| GS-AREA-06 | 하단 상태바는 읽기 전용이다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L119) |
| GS-DUP-01 | 속성, 블록 상태, 3D 검사기는 살펴보기의 '바라보는 블록' 패널 하나에 있다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L390) |
| GS-DUP-02 | '바라보는 블록'의 기본은 이름·위치·블록 상태와 빠른 전환이고, 블록 엔티티면 요약과 '편집'이 나온다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L391) |
| GS-DUP-03 | '바라보는 블록'의 고급은 물성 값(경도·폭발 저항·밝기·불투명), 선택 영역에서 같은 블록 찾기, NBT 트리다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L392) |
| GS-DUP-04 | 라이브러리의 '기록' 패널 위쪽은 내 작업(실행 취소 단계, 스냅샷), 아래쪽(고급)은 월드 변경 기록(찾기와 시간 되돌... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L393) |
| GS-DUP-05 | 월드 변경 기록은 살펴보기에 따로 나오지 않는다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L394) |
| GS-DUP-06 | 미리 만든 건축물 목록(건축 레시피)은 GUI 목표 화면에 없다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L395) |
| GS-DUP-07 | 좌측 선택 섹션은 영역 크기 한 줄과 늘이기·줄이기 같은 조작만 보여 준다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L396) |
| GS-DUP-08 | 우측 '영역 정보'는 중심, Pos1/Pos2, 블록 분포 같은 살펴보기만 보여 준다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L397) |
| GS-DUP-09 | 설정을 여는 패널은 없고, 설정은 상단바와 명령 팔레트로 연다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L398) |
| GS-ENT-01 | 디스플레이·마커·갑옷 거치대는 월드에서 클릭해 고르고, 선택 영역 기즈모와 같은 조작으로 옮기고 돌리고 크기를 바꾼다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L657) |
| GS-ENT-03 | 엔티티를 우클릭하거나 살펴보기에서 골라도 같은 '엔티티 편집' 창이 열린다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L659) |
| GS-ENT-04 | '엔티티 편집' 창의 내용은 대상 유형에 따라 바뀐다: 디스플레이는 속성과 변형 값, 갑옷 거치대는 자세(있는 거치대도)... | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L660) |
| GS-ENT-05 | 일반 NBT 직접 입력은 '엔티티 편집' 창의 고급 펼치기에 있다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L661) |
| GS-ENT-06 | 자세 모달과 NBT 편집기 모달은 따로 없고 엔티티 편집·블록 엔티티 편집 창으로 합쳐져 있다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L662) |
| GS-ENT-07 | 바라보는 블록이 블록 엔티티면 속성 패널에 요약과 '편집'이 나오고, 누르면 '블록 엔티티 편집' 창이 열린다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L663) |
| GS-ENT-08 | '블록 엔티티 편집' 창은 표지판 글처럼 유형별 칸이 기본이고, SNBT 직접 입력이 고급이다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L664) |
| GS-ENT-09 | 디스플레이 만들기는 살펴보기의 엔티티 패널에서 하고, 글자 디스플레이와 유형별 속성이 있으며 공통 고급 속성은 고급 펼치... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L665) |
| GS-ENT-10 | 선택 영역 엔티티 세기는 우측 영역 정보 패널에, 지우기(모두·아이템)는 뷰포트 선택 바의 더 보기에 있다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L666) |
| GS-FIND-01 | 명령 팔레트는 화면을 화면 ID(영어), 번역된 이름, 언어 파일의 찾기 키워드로 퍼지 검색해 찾는다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L592) |
| GS-FIND-02 | 명령 팔레트는 한글 초성으로도 화면을 찾는다(`ㅅㅌ` → 선택) | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L593) |
| GS-FIND-03 | 찾기 키워드는 언어마다 따로 있어 각 언어 사용자가 칠 낱말로 찾는다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L594) |
| GS-FIND-04 | 코드에 박힌 패널별 영어 별칭 목록은 없고, 화면 ID와 키워드만 쓴다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L595) |
| GS-FIND-05 | `/bp sys gui open <화면ID>`로 화면을 연다 | 수동 | - | 2026-12-11 23:05 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L596) |
| GS-FIND-06 | 사용자가 화면 열기 명령에 붙인 별칭(`/bp sys alias`)을 명령 팔레트가 함께 보여 준다 | 수동 | - | 2026-12-07 13:43 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L597) |
| GS-FIND-07 | 팔레트에서 화면을 여는 것도 `/bp sys gui open` 명령을 실행한 것으로 기록에 남는다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L598) |
| GS-FIND-08 | 팔레트 결과는 최근에 쓴 것, 자주 쓴 것이 먼저 나온다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L599) |
| GS-FIRST-01 | 에디터를 처음 열면 초기 설정부터 보인다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L540) |
| GS-FIRST-02 | 초기 설정의 모든 단계에 '건너뛰기'와 '기본값으로 시작'이 있다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L541) |
| GS-FIRST-03 | 초기 설정을 마치거나 건너뛰면 설정 파일에 완료 표시가 남고, 그 설정 파일을 복사해 온 곳에서는 초기 설정이 다시 뜨지... | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L542) |
| GS-FIRST-04 | 완료 표시가 없어도 설정 파일이 이미 있으면 기존 사용자로 보고 초기 설정을 띄우지 않으며 완료 표시만 남긴다 | 수동 | - | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L543) |
| GS-FIRST-05 | 초기 설정 항목은 넷(단축키 프리셋, 카메라 조작 방식, 에디터 크기(배율), '항상 전부 보기')이고 AI 연결은 없다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L544) |
| GS-FIRST-06 | 초기 설정에서 고른 항목은 고르는 즉시 뒤의 에디터에 반영된다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L545) |
| GS-FIRST-07 | AI 연결은 AI 패널을 처음 열 때 묻는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L546) |
| GS-FIRST-09 | 설정에서 튜토리얼을 파트별로 다시 연다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L548) |
| GS-FIRST-13 | 초기 설정의 Axiom 전환 버튼은 오른쪽 Shift로 열기·닫기, Axiom 키맵과 마우스, 왼쪽 도구 격자와 접힌 오... | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L552) |
| GS-FIRST-14 | 카메라 설정에서 클릭·드래그·휠 조합을 고치고, 레이아웃 설정에서 도구 배치만 다시 적용할 수 있다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L553) |
| GS-FIRST-16 | 고스트로만 보일 때 실행 버튼은 "여기서 실제로 하면 이렇게 됩니다"로 바뀌고, 실제 결과가 필요한 단계는 설명으로 대신한다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L555) |
| GS-FIRST-17 | 실제로 쓰는 튜토리얼은 끝에 튜토리얼이 만든 블록을 되돌릴지 묻는다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L556) |
| GS-FIRST-19 | 초기 설정이 끝나도 튜토리얼은 저절로 시작하지 않고, 끝 화면에서 "기본 튜토리얼 해 보기"와 "바로 시작" 중에 고른다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L558) |
| GS-FIRST-20 | 설정, F1 단축키 표, 명령 팔레트, 명령어 모두에서 같은 튜토리얼 파트 목록을 연다 | 수동 | - | 2026-12-11 23:05 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L559) |
| GS-FIRST-21 | 빈 상태 문구는 사과 대신 무엇을 하면 되는지와 그 행동 버튼을 보여 준다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L560) |
| GS-FIRST-22 | 기록 패널의 작업 줄마다 그 명령이 보이고, 누르면 복사하거나 명령 팔레트에 넣는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L561) |
| GS-FIRST-23 | GUI에서 실행한 직후 상태바에 그 명령을 잠깐 보여 주고, 설정에서 끌 수 있다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L562) |
| GS-FIRST-24 | 튜토리얼이 월드에 실제로 쓰는 단계는 평소 명령과 같은 길로 가므로 그 기능의 권한(`buildpali.edit` 등)이... | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L563) |
| GS-GHOST-02 | 상태(지워질 곳, 땅 보호로 건너뛸 곳, 겹쳐 덮어쓸 곳, 검증 결과, 마술봉·마스크가 고를 곳, 조각 미리보기)는 고정... | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L340) |
| GS-GHOST-03 | 범위(선택 영역, 붙여넣기 상자, 편집할 수 있는 땅, 브러시 반경, 서버 한도, 모양 있는 선택의 겉면)는 테마 색 테... | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L341) |
| GS-GHOST-04 | 의미 색은 테마와 상관없이 고정이다: 지움 빨강, 건너뜀 회색, 덮어씀 노랑, 검증의 틀림 빨강·빠짐 주황·맞음 초록 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L342) |
| GS-GHOST-05 | 상태 색에는 색맹을 위한 무늬가 있다: 지움은 X, 건너뜀은 빗금 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L343) |
| GS-GHOST-06 | 공기가 아닌 칸을 바꾸는 칸은 블록 고스트 위에 옅은 노란 테두리를 두고, 이 표시는 기본 켜짐이며 설정에서 끈다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L344) |
| GS-GHOST-07 | 상태가 놓일 것보다 앞선다: 땅 보호로 건너뛸 칸은 블록 고스트 대신 회색 빗금 칸, 지워질 칸은 빨간 X 칸으로 보인다 | 수동 | - | 2026-12-04 22:17 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L345) |
| GS-GHOST-08 | 범위 테두리는 벽 뒤로 흐리게 비친다 | 수동 | - | 2026-11-30 16:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L346) |
| GS-GHOST-09 | 블록 고스트와 색 고스트는 지형에 가려진다 | 수동 | - | 2026-12-04 22:17 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L347) |
| GS-GHOST-10 | 고스트 칸 수가 한도(설정에서 바꿈)를 넘으면 블록 고스트를 바깥 표면의 단색과 테두리로 바꿔 그리고, 상태 색은 그대로 둔다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L348) |
| GS-GHOST-11 | 큰 고스트를 바꿔 그리는 동안 상태바에 한 줄로 알린다 | 수동 | - | 2026-12-04 22:17 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L349) |
| GS-KEY-01 | 키는 키보드 포커스를 가진 곳 하나가 받고, 순서는 텍스트 칸, 팝업, 모달, 창, 도크, 뷰포트다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L461) |
| GS-KEY-02 | 텍스트 입력 중이 아니면 도크 버튼을 누른 뒤나 창을 클릭한 뒤에도 편집 키(8절 '에디터' 범위)가 동작한다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L462) |
| GS-KEY-03 | 모달이 열려 있으면 편집 키는 동작하지 않는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L463) |
| GS-KEY-05 | 텍스트 입력 중 글자, Shift+글자(Shift+T 포함), 숫자, Backspace는 입력으로 간다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L465) |
| GS-KEY-06 | 텍스트 입력 중 Ctrl+C/X/V/Z/Y/A는 에디터 동작이 아니라 텍스트 편집이다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L466) |
| GS-KEY-07 | 입력 칸에서 Enter는 값을 적용하고 포커스를 뷰포트로 돌려 바로 편집 키를 쓸 수 있게 한다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L467) |
| GS-KEY-08 | 입력 칸에서 Esc는 고치던 값을 되돌리고 포커스만 풀며, 창이나 에디터를 닫지 않는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L468) |
| GS-KEY-09 | 입력 칸에서 Tab은 다음 칸으로 간다 | 수동 | - | 2026-12-04 22:17 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L469) |
| GS-KEY-10 | 텍스트 입력 중인지는 한 곳에서 ImGui의 "텍스트 입력 중"(`WantTextInput`)으로 판단하고, "키보드를 ... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L470) |
| GS-KEYMAP-02 | 선택 추가 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L360) |
| GS-KEYMAP-03 | 도구 프리셋 1–5 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L361) |
| GS-LAYOUT-02 | 재료 칸을 누르면 패턴 창(카탈로그·즐겨찾기·미리 만든 패턴·최근 블록)이 열리고, 상단바의 패턴 버튼도 같은 창을 연다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L161) |
| GS-LAYOUT-04 | 좌측 명령 카테고리는 고정 6분류(선택, 편집, 도형, 조각·지형, 칠하기, 생성)이고, 분류를 누르면 도구·하위 모드가... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L163) |
| GS-LAYOUT-06 | 도구, 도구 프리셋, `/bp` 명령·별칭·매크로, 화면 열기를 우클릭 또는 핀으로 동적 바로가기에 꽂고 뺀다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L165) |
| GS-LAYOUT-08 | 선택 영역이 없으면 뷰포트 선택 바가 보이지 않고, 선택 영역을 고르면 뷰포트 아래 가운데에 나타난다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L167) |
| GS-LAYOUT-10 | 작업 모니터는 월드와 작업의 패널 하나이고 작업 모니터 모달은 없다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L169) |
| GS-MASK-01 | 기본 화면의 마스크는 '적용할 블록' 칸이고, 블록을 칩으로 고른 뒤 "고른 것만"과 "고른 것 빼고" 중 하나를 정한다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L156) |
| GS-MASK-02 | 마스크 문법 입력(`!air`, `#leaves` 등)과 조건 조립 창은 고급이다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L157) |
| GS-MASK-03 | '적용할 블록' 칸은 칠하기 도구와 채우기 섹션에서는 기본에, 다른 도구에서는 고급 안에 있다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L158) |
| GS-MASK-04 | 칩으로 나타낼 수 없는 마스크 문법이 들어 있으면 기본 칸은 그 문법을 읽기 전용으로 보여 주고 "고급에서 편집"으로 안내한다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L159) |
| GS-NAME-01 | 용어집의 '쓰지 않는 낱말'이 언어 파일(`ko_kr.json`)에 나오면 `staticAudit`이 실패한다 | 수동 | - | 2026-12-12 18:28 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L609) |
| GS-NAME-02 | UI 라벨에 `&`, `+` 같은 기호를 쓰지 않는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L610) |
| GS-NAME-03 | 사용자가 만드는 것(별칭·변수·프리셋·매크로)의 명령은 모두 `/bp sys` 아래에 있다 | 수동 | - | 2026-12-11 23:05 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L611) |
| GS-NAME-04 | `/bp sys args`는 `/bp sys args`로 옮기고, 옛 `/bp sys args`는 같은 동작으로 남되 도... | 수동 | - | 2026-12-11 23:05 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L612) |
| GS-NARROW-06 | 배율 1.0으로도 640×360에 못 미치면 작은 화면 모드로 도크를 모두 접고 상단바와 뷰포트만 남기며, 도구와 패널은... | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L579) |
| GS-NARROW-07 | 창을 키워 작은 화면 모드를 벗어나면 원래 배치로 돌아간다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L580) |
| GS-NARROW-08 | 에디터 UI 글꼴은 TTF/OTF만 쓰고, 기본은 내장 SUIT, 설정에서 사용자 글꼴을 고른다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L581) |
| GS-NARROW-09 | 뷰포트 안의 라벨(자 길이, 메모)은 게임 글꼴을 쓴다 | 수동 | - | 2026-12-12 00:24 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L582) |
| GS-OVL-01 | 팝업은 뒤를 어둡게 하지 않고 키보드 포커스를 가져가며, Esc·바깥 클릭·실행으로 닫힌다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L171) |
| GS-OVL-02 | 모달은 뒤를 어둡게 하고 키보드 포커스를 가져가며, Esc와 확인/취소로 닫힌다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L172) |
| GS-OVL-03 | 창은 뒤를 어둡게 하지 않고 누를 때만 키보드 포커스를 받으며, 닫기 버튼으로 닫힌다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L173) |
| GS-OVL-04 | 팝업 바깥을 클릭하면 팝업만 닫히고 그 클릭은 뷰포트로 넘어가지 않는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L174) |
| GS-PAL-01 | 명령 팔레트는 상단바 검색 칸 바로 아래에 팝업으로 뜨고, 열리면 입력 칸에 포커스가 가며 뒤를 어둡게 하지 않는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L175) |
| GS-PAL-02 | 팔레트에서 실행하면 팔레트가 닫히고, 실행한 것이 창이나 패널을 열면 포커스가 그쪽으로 간다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L176) |
| GS-PAL-03 | 팔레트에서 선택 작업 섹션을 고르면 창을 띄우지 않고 좌측 도크의 그 섹션을 펼쳐 첫 입력 칸에 포커스를 준다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L177) |
| GS-PAL-04 | 고른 섹션이 접힌 좌측 도크나 고급 펼치기 안에 있으면 도크와 펼치기를 연다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L178) |
| GS-PAL-05 | 선택 영역이 없어 섹션이 숨겨져 있으면 그 자리의 빈 상태 안내에 포커스를 준다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L179) |
| GS-PAL-06 | 설정 "섹션 열기: 도크 / 팝업"(기본 도크)을 팝업으로 바꾸면 팔레트에서 고른 섹션만 담은 작은 팝업이 팝업 규칙대로... | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L180) |
| GS-PERM-01 | 서버는 에디터 열기 권한 `buildpali.editor`(기본 OP 레벨 2)를 권한 요약에 넣는다 | 수동 | - | 2026-12-06 03:38 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L494) |
| GS-PERM-02 | `buildpali.editor`가 없으면 에디터가 열리지 않고 "에디터를 열 권한이 없습니다 (buildpali.edi... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L495) |
| GS-PERM-03 | 에디터 열기 권한이 없으면 튜토리얼과 초기 설정도 열리지 않는다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L496) |
| GS-PERM-04 | 싱글플레이 월드 주인은 치트 허용을 끈 월드에서도 에디터 열기와 모든 기능이 된다 | 수동 | - | 2026-12-06 03:38 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L497) |
| GS-PERM-05 | LAN으로 들어온 다른 플레이어는 서버 규칙(권한 노드와 OP 레벨)을 따른다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L498) |
| GS-PERM-07 | 권한 없는 버튼·도구·섹션은 숨기지 않고 흐리게 자물쇠와 함께 보인다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L500) |
| GS-PERM-08 | 권한 없는 기능을 누르면 명령을 보내지 않고 필요한 권한 노드 이름을 알려 준다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L501) |
| GS-PERM-09 | 명령 팔레트도 권한 없는 항목에 같은 자물쇠 표시를 한다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L502) |
| GS-PERM-10 | BuildPali가 없는 서버에서는 에디터 단축키를 눌러도 에디터가 열리지 않고 "이 서버에서는 BuildPali를 쓸 ... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L503) |
| GS-PERM-11 | 슬라이더는 서버 한도에서 멈추고 끝에 한도를 표시한다 | 수동 | - | 2026-12-04 22:17 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L504) |
| GS-PERM-12 | 입력 칸에 서버 한도를 넘는 값을 치면 한도로 맞추고 칸 아래에 "서버 한도 64" 같은 한 줄을 보여 준다 | 수동 | - | 2026-12-04 22:17 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L505) |
| GS-PRESET-01 | BP는 블록 팔레트·변형 스튜디오·갑옷 거치대 자세 프리셋을 기본으로 싣지 않는다(기본으로 싣는 것은 기능 프리셋뿐) | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L51) |
| GS-PRESET-02 | 각 프리셋 자리에는 빈 슬롯과 "지금 것 저장하기"가 있고, 비어 있으면 저장하는 법을 빈 상태 안내로 알려 준다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L52) |
| GS-PRESET-06 | `alias_exports/`와 클라이언트의 `palette_presets/*.txt`는 프리셋 묶음 형식으로 옮긴다 | 수동 | - | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L56) |
| GS-PRESET-07 | `/bp sys preset`의 list, info, import, export, enable, disable, remo... | 수동 | - | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L57) |
| GS-PRESET-08 | `/bp sys alias export·import`는 같은 형식의 별칭 칸만 다룬다 | 수동 | - | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L58) |
| GS-PRESET-09 | GUI의 각 프리셋 자리에서 내보내기와 가져오기를 할 수 있다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L59) |
| GS-PRESET-10 | 가져온 프리셋에는 출처(파일 이름)를 표시한다 | 수동 | - | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L60) |
| GS-PRESET-13 | WorldEdit 호환 별칭(`we_compat.json`)은 모드에 싣지 않고, 받아서 넣을 때만 쓴다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L63) |
| GS-PRESET-14 | 프리셋은 명령에서 `$이름`으로 부르고, 프리셋의 패턴·마스크와 `/bp sys args` 변수는 한 이름 공간이다 | 수동 | - | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L64) |
| GS-PRIN-02 | 명령어로 할 수 있는 일은 GUI에서 최소한 명령 팔레트로 닿는다(`/`로 시작하는 입력은 그 명령으로 실행) | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L46) |
| GS-PRIN-03 | GUI에서 만든 프리셋은 명령어에서 이름으로 부를 수 있다 | 수동 | - | 2026-12-07 13:43 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L47) |
| GS-PRIN-04 | 재료 칸은 패턴 프리셋 이름을 그대로 받는다 | 수동 | - | 2026-12-07 13:43 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L48) |
| GS-PRIN-05 | 명령 팔레트는 사용자 별칭을 받아 실행한다 | 수동 | - | 2026-12-07 13:43 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L49) |
| GS-PROT-01 | 땅 보호 연동은 서버 설정으로 켜고 기본은 꺼져 있다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L506) |
| GS-PROT-04 | 보호 검사는 Logic의 계약 하나와 플랫폼별 어댑터로 묻고, Fabric은 Common Protection API를 지... | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L509) |
| GS-PROT-06 | 땅 보호를 켰는데 연결된 보호 모드가 없으면 서버 시작 로그에 "땅 보호 검사: 연결된 곳 없음"을 남긴다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L511) |
| GS-PROT-07 | 편집 결과에 "남의 땅이라 N개 블록을 건너뜀"을 보여 준다 | 수동 | - | 2026-12-12 18:28 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L512) |
| GS-PROT-08 | 관리자 우회 권한 `buildpali.bypass.protection`(기본 OP 레벨 4)이 있으면 땅 보호를 건너뛰지... | 수동 | - | 2026-12-06 03:38 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L513) |
| GS-PROT-10 | 미리보기에서 땅 보호로 건너뛸 블록과 편집할 수 있는 범위를 보여 준다(7절 고스트 규칙) | 수동 | - | 2026-12-04 22:17 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L515) |
| GS-STAGE-01 | 명령 팔레트와 단축키는 기본/고급 단계와 상관없이 모든 화면에 닿는다 | 수동 | - | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L150) |
| GS-STAGE-02 | 각 패널과 도구 옵션 아래에 '고급' 펼치기가 있고, 펼친 상태는 화면별로 기억한다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L151) |
| GS-STAGE-03 | 설정의 '항상 전부 보기'를 켜면 모든 펼치기가 열리고 고급 전용 패널과 창이 도크·메뉴에 나타난다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L152) |
| GS-STAGE-04 | '항상 전부 보기'가 꺼져 있어도 고급 창과 패널은 명령 팔레트로 열린다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L153) |
| GS-TOOL-01 | 도구 옵션의 기본은 도구당 3개 이하(위 표의 기본 1-3)이고, 나머지는 '고급' 펼치기 안에 있다. 재료는 세지 않는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L154) |
| GS-TOOL-02 | 대칭은 도구 옵션이 아니라 도구 아래 공통 동작 줄의 켜고 끄기로, 모든 도구에 걸린다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L155) |
| GS-VIEW-01 | 뷰포트 위쪽에 '기본' 탭, 저장한 시점 탭들, 끝에 `+`가 있는 탭 줄이 있다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L677) |
| GS-VIEW-04 | 탭을 가운데 클릭하면 탭만 닫히고 시점은 목록에 남는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L680) |
| GS-VIEW-05 | 탭을 우클릭하면 이름 바꾸기, 위치 고정(핀), 지우기를 할 수 있다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L681) |
| GS-VIEW-07 | 탭을 바꾸면 보이기 레이어도 바뀌고, 선택 영역과 도구는 그대로다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L683) |
| GS-VIEW-08 | 월드 패널에는 시점 목록과 카메라 경로 그림이 없다(탭 줄로 옮김) | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L684) |
| GS-VIEW-09 | 좁은 화면에서 탭이 넘치면 '나머지' 펼침 하나로 접힌다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L685) |
| GS-VIEW-10 | 작은 화면 모드에서는 탭 줄 대신 현재 시점 이름 하나만 보인다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L686) |
| GS-WIN-02 | 블록 치환은 따로 뜨지 않고 채우기 섹션의 '바꾸기' 고급에 있다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L439) |
| GS-WIN-03 | 창은 뷰포트 오른쪽 위에 열리고 끌어서 옮길 수 있으며 도크에 붙지 않는다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L440) |
| GS-WIN-05 | 같은 창은 하나만 열리고, 이미 열린 창을 다시 열면 맨 앞으로 온다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L442) |
| GS-WIN-06 | 클릭한 창이 맨 앞으로 오고 키보드 포커스를 받는다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L443) |
| GS-WIN-09 | 창은 뷰포트 밖(도크 위)으로 끌 수 없다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L446) |
| GS-WIN-12 | 다시 연 창은 설정과 상관없이 입력하던 값을 유지한다 | 수동 | - | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L449) |
| GS-WORLD-01 | 월드 장면의 시계 다이얼을 돌리면 서버의 시간이 바뀌고 하늘이 따라 바뀐다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L703) |
| GS-WORLD-02 | 월드 장면의 물건(침대·농장·몹·서버·플레이어)을 누르면 그 규칙 타일 세부 화면이 열리고, 거기서 바꾼 규칙이 서버에 ... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L704) |
| GS-WORLD-03 | 우측 도크 맨 위에 아이콘 칩 한 줄(빠른 줄)이 있고, 어느 활동 탭에서든 보인다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L705) |
| GS-WORLD-04 | 장면·세부 화면의 타일이나 다이얼, 설정 항목을 우클릭 또는 핀으로 빠른 줄에 고정한다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L706) |
| GS-WORLD-05 | 빠른 줄의 칩은 누르면 토글하고, 값이 있는 칩은 끌어서 바꾸거나 누르면 숫자를 입력하며, 이름은 툴팁으로 보인다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L707) |
| GS-WORLD-06 | 빠른 줄의 기본 칩은 시간, 날씨, 노클립, 먼 거리 손 닿기, 강제 놓기, 격자 맞추기이고, 사용자가 빼고 더한다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L708) |
| GS-WORLD-07 | 규칙·능력·시간 같은 값은 명령 팔레트에서 이름이나 초성으로 찾아 바로 바꾼다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L709) |
| GS-WORLD-08 | 월드 패널에는 장면만 남고, 애니메이션 다시 짓기는 뷰포트 선택 바의 더 보기에 있다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L710) |
| GS-WORLD-09 | 장면에서 꺼진 물건은 흐림에 더해 흑백과 작은 사선 표시로 보인다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L711) |
| GS-WORLD-10 | 장면 구석의 목록 보기 버튼이 '모든 규칙' 목록(아이콘, 짧은 이름, 찾기 칸)을 열고, 장면에 자리가 없는 규칙·버전... | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L712) |
| GS-WORLD-12 | 장면은 Minecraft 버전마다 따로 그린다 | 수동 | - | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L714) |
| GS-WORLD-13 | Tab이나 방향키로 장면 속 물건 사이를 옮기고 Space로 켜고 끄며, 포커스가 간 물건은 윤곽과 이름을 보인다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L715) |
| GS-WORLD-14 | 장면 그림은 게임 렌더러로 텍스처에 그리고, ImGui에는 그 이미지와 클릭 영역 목록만 넘긴다 | 수동 | - | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L716) |
| NF-11 | 외부 모드 호환(Sodium, 빛 엔진 등) | 수동 | - | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L280) |
| SELG-CHUNK-01 | `/bp selection chunk`는 서 있는 청크 한 칸을 월드 바닥부터 꼭대기까지 선택한다 | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L502) |
| SELG-CLEAR-01 | `/bp selection clear`는 현재 선택을 지우고, `/bp selection region clear`는 `s... | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L521) |
| SELG-ELLI-01 | `/bp selection ellipsoid <rx> <ry> <rz> [at=x,y,z]`는 중심(생략 시 플레이어 위... | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L529) |
| SELG-EXP-02 | 방향을 생략하거나 `me`를 쓰면 플레이어가 바라보는 수평 방향(동서남북)으로 적용된다 | 수동 | - | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L509) |
| SELG-EXP-03 | 알 수 없는 방향 단어는 선택을 바꾸지 않고 잘못된 방향이라고 알린다 | 수동 | - | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L510) |
| SELG-INFO-01 | `/bp selection info`와 `size`는 두 모서리, 축별 크기(양 끝 포함), 블록 수를 한 줄로 알리고,... | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L520) |
| SELG-INSET-01 | `/bp selection inset`/`outset <거리>`는 여섯 면을 모두 그 거리만큼 안/밖으로 옮긴다 | 수동 | - | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L513) |
| SELG-POLY-02 | `/bp selection lasso3d finish`는 꼭짓점들의 볼록 껍질 안 블록을 선택하고, 감싸는 상자가 400... | 수동 | - | 2026-11-13 16:36 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L528) |
| SELG-POS-01 | 인자 없는 `/bp selection pos1`/`pos2`는 플레이어가 서 있는 블록 위치를 그 점으로 정한다 | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L499) |
| SELG-POS-03 | `/bp selection pos1 ray`/`pos2 ray`는 256블록 안에서 바라보는 블록을 그 점으로 정한다 | 수동 | - | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L501) |
| SELG-SHAPE-01 | `/bp selection sphere <반지름> [at=x,y,z]`는 그 중심(생략 시 플레이어 위치)과 반지름(1~... | 수동 | - | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L548) |
| SELG-SHIFT-01 | `/bp selection shift`는 두 점을 같은 거리만큼 옮기고 블록은 건드리지 않는다 | 수동 | - | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L512) |

## 정상

| ID | 서술 | 증거 | 확인 | 코드 변경 | 문서 |
|---|---|---|---|---|---|
| GS-GHOST-01 | 놓일 것(도형, 브러시, 붙여넣기, 끌어 옮기기·복제, 글자, 나무·지물, 구조물, 그라데이션, 멀티플레이 튜토리얼)은 ... | `ghost.matches_placed` | 2026-12-07 12:07 | 2026-12-04 22:17 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L339) |
| GUI-05 | 편집 카메라 | `camera.editor_cam_moves_view`, `camera.chunks_follow_camera`, `FirstPersonBuilderModeTest` | 2026-12-07 12:31 | 2026-11-27 21:57 | [docs/FEATURES.md](../../docs/FEATURES.md#L214) |
| GUI-17 | 메모(주석) | `annotations.pin_and_draw` | 2026-12-07 12:31 | 2026-11-13 16:36 | [docs/FEATURES.md](../../docs/FEATURES.md#L226) |
| NF-04 | 서버 전체 작업 대기열(한 사람이 서버를 막지 않음) | `edit.jobs_apply_in_order`, `edit.bad_biome_frees_slot` | 2026-12-07 13:30 | 2026-11-13 16:36 | [docs/FEATURES.md](../../docs/FEATURES.md#L273) |
| ADM-CFG-03 | `config/worldedit/schematics`의 설계도도 BuildPali 설계도 목록에 나오고 불러올 수 있으며... | `schem.worldedit_interop` | 2026-12-07 14:32 | 2026-11-13 16:36 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L732) |
| ADM-MOD-03 | BuildPali가 저장한 `.nbt`는 게임의 구조물 코드가 블록 방향과 상자 내용을 유지해 놓는다 | `schem.vanilla_places_our_nbt` | 2026-12-07 14:32 | 2026-11-13 16:36 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L718) |
| BR-02 | 클립보드 브러시 | `brush.sweep_clipboard`, `SweepPathTest` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L148) |
| BR-03 | 매끄럽게·올리기·내리기 | `brush.raise`, `brush.flatten` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L149) |
| BR-04 | 중력 | `brush.gravity_clipboard_fall`, `GravityBrushTest` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L150) |
| BR-06 | 숲·흩뿌리기 | `brush.feature_forest`, `brush.scatter` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L152) |
| BR-08 | 스플라인·현수선·표면 스플라인 | `brush.spline_joins_shapes`, `brush.catenary_hangs`, `SplineBrushTest`, `CatenaryBrushTest`, `SurfaceSplineBrushTest` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L154) |
| BR-10 | 깨뜨리기·녹이기·거칠게·팽창 | `brush.shatter_cracks`, `brush.melt_rounds_cube`, `brush.roughen_remove_add`, `brush.dilate_fills_inside_corner`, `ShatterBrushTest`, `MorphBrushTest` | 2026-12-07 14:32 | 2026-09-13 05:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L156) |
| BR-12 | 손으로 그리기·이음 메우기 | `brush.freehand_draw_joins`, `brush.weld_holes`, `brush.blend_seam` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L158) |
| BRG-RAISE-01 | 높이기/낮추기 브러시는 반지름 안 지형 표면을 올리거나 내린다 | `brush.raise` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L635) |
| CMD-SCHEM-01 | `schem save <이름>`은 클립보드를 `config/buildpali/schematics/<이름>.nbt`(바닐라... | `schem.cli_roundtrip`, `schem.vanilla_places_our_nbt` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L371) |
| CMD-SCHEM-04 | `schem export <이름> [overwrite=true]`는 WorldEdit 폴더에 `.schem`으로 내보낸다... | `schem.export_to_worldedit` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L374) |
| CMD-SCHEM-05 | `schem code [이름]`은 `bpstruct1:` 공유 코드를 만든다 | `schem.code_install` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L375) |
| SCH-01 | 저장·불러오기·목록·지우기 | `schem.cli_roundtrip`, `schem.browser_delete` | 2026-12-07 14:32 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L112) |
| SCH-02 | WorldEdit 형식 호환(.schem) | `schem.worldedit_interop`, `schem.export_to_worldedit` | 2026-12-07 14:32 | 2026-10-07 08:52 | [docs/FEATURES.md](../../docs/FEATURES.md#L113) |
| SCH-05 | 스키매틱 브라우저(썸네일·폴더) | `schem.browser_thumbnail`, `schem.browser_folders_search` | 2026-12-07 14:32 | 2026-11-26 14:04 | [docs/FEATURES.md](../../docs/FEATURES.md#L116) |
| REG-09 | 선·곡선 | `tool.path_curve` | 2026-12-07 14:39 | 2026-11-13 16:36 | [docs/FEATURES.md](../../docs/FEATURES.md#L74) |
| GUI-18 | 블록 팔레트·스포이트 | `palette.pick_block`, `mouse.eyedropper_and_click_replace`, `ui.palette_hub`, `BlockPatternModelShareTest` | 2026-12-07 15:00 | 2026-12-07 13:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L227) |
| CMD-AI-MCP-01 | `ai mcp start [포트]`는 127.0.0.1에 MCP 서버를 연다(기본 포트 25580). `status`·`... | `FabricMcpServiceTest`, `mcp.propose_ghost_apply_and_reject` | 2026-12-07 16:39 | 2026-11-19 17:53 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L484) |
| CMD-AI-MCP-02 | 외부 에이전트의 편집 제안은 `proposals`로 보고 `approve`·`apply`·`reject`로 처리한다 | `FabricMcpServiceTest`, `mcp.propose_ghost_apply_and_reject` | 2026-12-07 16:39 | 2026-11-19 17:53 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L485) |
| GUI-19 | 핫바 기록 | `creative.hotbar_history`, `BlockHistoryManagerTest` | 2026-12-07 16:39 | 2026-11-13 16:36 | [docs/FEATURES.md](../../docs/FEATURES.md#L228) |
| NF-07 | 빛 계산이 바닐라와 같음 | `light.fast_matches_vanilla` | 2026-12-07 16:51 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L276) |
| GUI-06 | 저장한 시점 | `views.saved_view_round_trip`, `SavedViewStoreTest` | 2026-12-07 17:07 | 2026-12-04 20:55 | [docs/FEATURES.md](../../docs/FEATURES.md#L215) |
| SCH-04 | 블록 엔티티 보존(상자 내용) | `blockentity.schem_roundtrip_chest`, `BlockEntityTransformerTest` | 2026-12-07 17:35 | 2026-12-04 22:17 | [docs/FEATURES.md](../../docs/FEATURES.md#L115) |
| ADM-PERM-02 | 권한 모드가 없거나 노드에 값이 없으면 그 노드의 기본 OP 레벨 이상인 플레이어만 허용한다 | `permissions.mod_answers_decide` | 2026-12-07 20:12 | 2026-12-04 20:55 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L691) |
| BR-09 | 높이맵·이미지 | `gen.heightmap_image_and_brush`, `brush.image_paints_ground`, `HeightmapBrushTest`, `ImageBrushTest` | 2026-12-07 20:12 | 2026-12-06 03:38 | [docs/FEATURES.md](../../docs/FEATURES.md#L155) |
| CMD-SYS-JOB-02 | `pause`/`resume`/`stop`/`cancel [id/all]`: stop은 바뀐 블록을 남기고 cancel은... | `jobs.monitor_live`, `cmd.refusals_and_sys_answers` | 2026-12-07 20:21 | 2026-11-13 16:36 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L302) |
| CLG-HIST-01 | 복사와 클립보드 변환은 기록에 한 칸씩 남고, `/bp history clip undo`/`redo`는 이전/다음 칸을 ... | `clipboard.history_undo` | 2026-12-07 22:40 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L590) |
| CMD-OBJECT-01 | `object scan [5~50, 기본 15] [at=x,y,z]`은 주변의 이어진 구조물을 객체로 찾는다 | `object.move_keeps_state_and_undoes` | 2026-12-07 22:40 | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L429) |
| CMD-OBJECT-03 | `object move <dx dy dz>`(각 -256~256)는 선택한 객체를 블록 상태째 옮기고 되돌릴 수 있다. ... | `object.move_keeps_state_and_undoes`, `VoxelObjectModifierTest` | 2026-12-07 22:40 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L436) |
| REG-05 | 매끄럽게·자연스럽게 | `edit.snowsmooth`, `SnowSmootherTest` | 2026-12-07 22:40 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L70) |
| CLIP-06 | 클립보드 기록 | `clip.history_modal`, `ClipboardHistoryStoreTest` | 2026-12-08 00:36 | 2026-12-07 20:31 | [docs/FEATURES.md](../../docs/FEATURES.md#L103) |
| CMD-EDIT-28 | `edit deform <식>`: 대입식(`y+=...`)이면 각 칸이 옮겨진 점의 블록을 가져오고, 참/거짓 식이면 거... | `edit.deform_moves_blocks`, `DeformExpressionTest` | 2026-12-08 00:36 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L125) |
| CMD-SCHEM-08 | 구·원기둥·올가미로 복사한 설계도는 그 모양 안의 칸만 저장되어, 붙여 넣을 때 모양 밖은 그대로 남는다 | `schem.nbt_keeps_copy_shape` | 2026-12-08 00:36 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L381) |
| CMD-SYS-JOB-01 | `sys job status`/`list`는 내 작업 대기열과 활성 작업을 보여 준다 | `cmd.refusals_and_sys_answers` | 2026-12-08 01:33 | 2026-11-13 16:36 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L301) |
| CMD-NAV-01 | 나침반 왼쪽 클릭은 조준한 블록으로 `nav jumpto`, 오른쪽 클릭은 `nav thru`를 실행한다(멀리 있는 블록도) | `tool.compass_far_jump` | 2026-12-08 02:09 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L409) |
| CMD-TREE-01 | `/bp` 트리는 구조 규칙을 지킨다: 잡동사니 분류(`util`) 없음, 트리에 낱말로 등록한 옵션과 글 한 칸 옵션 ... | `docs.command_tree_shape`, `CommandTreeLintTest` | 2026-12-08 02:09 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L13) |
| GS-KEYMAP-06 | 실행 취소 / 다시 실행 | `row.keys.undo_redo` | 2026-12-08 02:09 | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L364) |
| GS-KEYMAP-07 | 복사 / 잘라내기 / 붙여넣기, 클립보드 회전 / 역회전 | `row.keys.copy_rotate_cut_paste` | 2026-12-08 02:09 | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L365) |
| GS-KEYMAP-08 | 커서가 기즈모 화살표·고리에 있으면 선택 영역 블록을, 아니면 클립보드를 반전 | `row.keys.ctrl_f_flips_on_arrow` | 2026-12-08 02:09 | 2026-12-08 02:27 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L366) |
| UT-01 | 위·아래 층·천장·통과·점프 | `tool.compass_far_jump` | 2026-12-08 02:09 | 2026-12-04 22:17 | [docs/FEATURES.md](../../docs/FEATURES.md#L176) |
| SELG-WAND-01 | 설정된 선택 완드로 블록을 왼쪽 클릭하면 pos1, 오른쪽 클릭하면 pos2가 그 블록으로 정해진다 | `sel.toggleeditwand_report` | 2026-12-09 01:15 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L496) |
| BRG-TER-01 | `/bp terrain brush <타입> [반지름] [강도]`(타입 `smooth`·`erode`·`raise`·`lo... | `TerrainCommandsTest` | 2026-12-09 17:00 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L665) |
| BRG-TER-02 | raise는 반지름 안 표면 위에 블록을 쌓고, lower는 위에서부터 깎으며, 땅이 없는 열은 건너뛴다 | `TerrainBrushesTest` | 2026-12-09 17:00 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L666) |
| BRG-TER-03 | 강도 0의 smooth는 아무것도 바꾸지 않고, smooth는 평평한 땅은 두고 솟은 곳만 깎는다 | `TerrainBrushesTest` | 2026-12-09 17:00 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L667) |
| CMD-TERRAIN-01 | `terrain brush <smooth/erode/raise/lower> [1~50, 기본 5] [0~1, 기본 0.5... | `TerrainCommandsTest`, `TerrainBrushesTest` | 2026-12-09 17:00 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L397) |
| CMD-TERRAIN-02 | `terrain generate <perlin/simplex/flat> [1~128, 기본 32] [시드] [at=x,y... | `TerrainCommandsTest`, `TerrainGenerationNoiseTest` | 2026-12-09 17:00 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L403) |
| SCH-03 | 옛 형식(.schematic) | `LegacySchematicFormatTest`, `LegacyIdMetaMapperTest` | 2026-12-09 17:00 | 2026-11-13 16:36 | [docs/FEATURES.md](../../docs/FEATURES.md#L114) |
| TER-01 | 지형 브러시(terrain 모듈) | `TerrainBrushesTest` | 2026-12-09 17:00 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L191) |
| TER-02 | 절차적 지형 생성 | `TerrainGenerationNoiseTest` | 2026-12-09 17:00 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L192) |
| BR-07 | 몹 지우기·불 끄기 | `util.extinguish` | 2026-12-09 17:10 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L153) |
| CMD-EDIT-19 | `edit flora [1~100, 기본 10]`은 땅 위에 꽃·풀을, `edit forest [수종, 기본 tree] ... | `gen.flora_and_forest`, `FloraSelectionCommandTest` | 2026-12-09 17:10 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L105) |
| CMD-GEN-03 | `gen heightmap <파일> <패턴> [최대높이]`는 픽셀 밝기만큼 높은 기둥을 세운다. 선택 영역이 있으면 그 ... | `gen.heightmap_image_and_brush` | 2026-12-09 17:10 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L259) |
| CMD-GEN-MAZE-01 | `gen maze <벽 패턴> [방크기 1~50, 기본 5] [벽두께 1~10, 기본 1]`는 선택 영역 높이의 벽으로 ... | `gen.maze_pattern_walls`, `MazeSelectionCommandTest` | 2026-12-09 17:10 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L240) |
| CMD-GEN-MAZE-04 | `-s`는 rect/circle/half/quarter. 원기둥·타원체·다각형 선택이면 미로가 그 모양을 따른다 | `gen.maze_in_cylinder_selection`, `gen.maze_quarters_round_pond`, `PolarMazeTest` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L243) |
| CMD-GEN-MAZE-05 | `-e`는 입구 개수(0은 닫힘) 또는 방위·각도·블록 자리·in 목록, 여러 층이면 `층:위치`. 없으면 1층 무작위 1개 | `MazeEntrancesTest`, `gen.maze_seed_and_doors` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L244) |
| CMD-GEN-MAZE-06 | `-l`은 선택 높이를 층으로 나누고(층마다 3 이상), `-v`는 위층 길 비율(기본 2), `-c`는 비계(기본) 또... | `gen.maze_three_levels`, `MazeLevelsTest`, `gen.maze_hard_ladders_goal` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L245) |
| CMD-GEN-MAZE-07 | `-w`는 문 너비(기본 2), `-r`은 시드: 같은 시드면 같은 미로이고 결과 메시지에 시드가 나온다 | `gen.maze_seed_and_doors`, `MazeStyleTest` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L246) |
| CMD-GEN-MAZE-09 | `-g`는 입구에서 가장 먼 방에 목표 블록, `-p`는 거기서 가장 가까운 출구(`,first`면 첫 입구)까지 정답 ... | `gen.maze_solution_path`, `gen.maze_solution_path_levels`, `MazeCutAndPathTest` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L248) |
| CMD-GEN-MAZE-10 | `-m`은 층마다 벽 재질(아래층부터, 모자라면 처음부터 다시) | `gen.maze_level_materials` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L249) |
| CMD-GEN-MAZE-11 | `-d easy/normal/hard`는 나머지 옵션을 채우고, 직접 쓴 옵션이 우선한다. hard는 후보 중 가장 어려... | `MazeExtrasTest`, `gen.maze_hard_ladders_goal` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L250) |
| CMD-GEN-MAZE-12 | 마스크가 켜져 있으면 마스크가 허락한 곳에 맞춰 만들고, 남는 방이 둘보다 적거나 바깥 둘레에 방이 없으면 거절한다 | `gen.maze_under_mask`, `gen.maze_round_cut_by_mask` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L251) |
| CMD-GEN-MAZE-14 | GUI 미로 도구의 미리보기는 서버와 같은 계산이고, 켜면 시드가 정해져 그대로 생성하면 같은 미로가 된다(선택 모양은 ... | `gen.maze_preview_is_the_maze`, `gen.maze_preview_cut_shape` | 2026-12-09 17:10 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L253) |
| CMD-NEAR-01 | `near drain <1~256> [at=x,y,z]`은 주변의 물과 용암을 없앤다 | `util.drain` | 2026-12-09 17:10 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L346) |
| CMD-NEAR-03 | `near removeabove`/`removebelow <크기> [높이] [at=x,y,z]`는 위·아래 블록을 없앤다 | `util.removeabove` | 2026-12-09 17:10 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L348) |
| CMD-NEAR-04 | `near extinguish`(`ex`) `[1~200, 기본 40] [at=x,y,z]`은 주변 불을 끈다 | `util.extinguish` | 2026-12-09 17:10 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L349) |
| CMD-SYS-PERF-02 | `sys perf`는 인자 없이 상태를 보여 주고, `<효과/all> <상태>`로 조명·이웃 갱신 같은 부작용을 정한다 | `util.perf_side_effects` | 2026-12-09 17:10 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L423) |
| GEN-08 | 미로 | `gen.maze_three_levels`, `MazeLevelsTest`, `RegionMazeTest` | 2026-12-09 17:10 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L90) |
| GEN-09 | 바닐라 지형지물·구조물 | `gen.vanilla_feature`, `gen.vanilla_structure` | 2026-12-09 17:10 | 2026-12-07 20:31 | [docs/FEATURES.md](../../docs/FEATURES.md#L91) |
| REG-10 | 숲·식물 | `gen.flora_and_forest`, `FloraSelectionCommandTest` | 2026-12-09 17:10 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L75) |
| SELG-SHAPE-02 | `/bp selection cylinder <반지름> <높이> [at=x,y,z]`는 바닥 중심(생략 시 플레이어 위치)... | `gen.maze_in_cylinder_selection` | 2026-12-09 17:10 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L549) |
| UT-02 | 물 빼기·용암/물 고치기 | `util.drain` | 2026-12-09 17:10 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L177) |
| UT-03 | 위·아래·근처 지우기 | `util.removeabove` | 2026-12-09 17:10 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L178) |
| UT-04 | 근처 바꾸기 | `util.replacenear` | 2026-12-09 17:10 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L179) |
| CMD-EDIT-GENERATE-01 | `edit generate <패턴> <식> [mask=] [box=]`은 선택 영역(또는 box) 중심 기준 x, y, ... | `util.timeout_stops_generate`, `ExpressionParserTest`, `OptionsSiblingOrderingTest` | 2026-12-09 18:53 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L143) |
| CMD-SHAPE-06 | 모든 도형은 `scale=<배율>` 또는 `scale=x,y,z`(각 0.1~8)로 도형 자신의 축을 따라 늘이거나 줄인... | `ShapeTransformTest`, `shape.dir_and_scale` | 2026-12-09 18:53 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L194) |
| CLG-COPY-01 | `/bp clip copy`는 선택 영역의 블록(공기 포함)을 클립보드에 담고 원본은 그대로 둔다 | `clipboard.copy_paste` | 2026-12-10 03:21 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L560) |
| CLIP-01 | 복사·잘라내기·붙여넣기 | `clipboard.copy_paste`, `ClipboardImplTest` | 2026-12-10 03:21 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L98) |
| CMD-CLIP-01 | `clip copy`는 선택 영역을 플레이어 발 위치 기준으로 복사한다(`-e` 엔티티, `-b` 바이옴, `-eb` 둘 다) | `clipboard.copy_paste` | 2026-12-10 03:21 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L207) |
| CMD-CLIP-05 | `clip paste`는 `-a`(공기 건너뜀), `-o`(복사 원점에 배치), `-s`(붙여넣은 범위로 선택 이동) 옵... | `clipboard.slots_rotate_axis_flip_paste_opts`, `CommandOptionsTest` | 2026-12-10 03:21 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L215) |
| CMD-CLIP-10 | `clip save/load/list/delete <이름>`은 활성 클립보드를 이름 붙은 슬롯에 저장·불러오기·목록·삭제한다 | `clipboard.slots_rotate_axis_flip_paste_opts`, `NamedClipboardStoreTest` | 2026-12-10 03:21 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L234) |
| CMD-EDIT-24 | `edit relight`는 선택 영역의 블록과 광원을 다시 계산해 갱신된 블록 수를 알린다 | `clipboard.slots_rotate_axis_flip_paste_opts` | 2026-12-10 03:21 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L115) |
| CMD-HELP-01 | `/bp help`는 카테고리 목록, `/bp help <경로>`는 그 카테고리나 명령의 도움말을 보여 준다 | `help.bare_equals_help` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L29) |
| CMD-HELP-02 | 하위 명령 없이 카테고리나 명령만 치면(`/bp sys`, `/bp edit move`) 그 도움말이 나온다 | `help.bare_equals_help` | 2026-12-10 03:21 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L30) |
| CMD-HELP-04 | 잘못된 경로에서 돌아가기를 누르면 마지막으로 맞은 도움말이 열린다. 첫 단어부터 틀리면 첫 화면으로 돌아간다 | `help.bare_equals_help` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L32) |
| CMD-SYS-ALIAS-01 | `sys alias add <이름> <명령>`으로 만든 별칭은 `/bp <이름>`으로 실행되고, `info`·`list`... | `commands.alias_info_transfer_palette`, `AliasStoreTest` | 2026-12-10 03:21 | 2026-12-09 23:46 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L277) |
| GS-KEY-04 | 텍스트 입력 중에는 Ctrl+P, Alt+1~5, F1, F6/Shift+F6만 단축키로 받는다 | `row.keys.text_input_and_focus_zones` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L464) |
| GS-KEYMAP-14 | 다음 / 이전 영역으로 포커스 (비입력 시 Ctrl+0~3 직접 이동 포함) | `row.keys.text_input_and_focus_zones` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L372) |
| GS-LAYOUT-09 | 우측 활동은 넷(살펴보기, 라이브러리, 월드와 작업, AI)이고, 모든 우측 패널은 정확히 한 활동에 속한다 | `EditorScreenIdTest`, `ui.activities_cover_panels` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L168) |
| GS-PRIN-01 | GUI가 보내는 명령 문자열은 서버의 `/bp` 명령 트리에서 파싱된다 | `commands.gui_buttons_parse` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L45) |
| GS-WIN-04 | 창은 여러 개를 함께 열 수 있고, 모달이 열려도 밑의 창은 닫히지 않는다 | `ImGuiWindowManagerTest`, `ui.window_stack_and_escape` | 2026-12-10 03:21 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L441) |
| GS-WIN-07 | Esc는 팝업, 모달, 포커스가 있는 창 순서로 한 번에 하나만 닫는다 | `ImGuiWindowManagerTest`, `ui.window_stack_and_escape` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L444) |
| GS-WORLD-11 | 서버가 보낸 규칙은 모두 장면이나 '모든 규칙' 목록 어딘가에 있다(장면에 없는 규칙은 목록에 자동으로 들어감) | `world.all_rules_covered` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L713) |
| GUI-12 | 월드 속성(시간·게임 규칙) | `world.properties_panel`, `world.time_field`, `world.block_rules`, `world.all_rules_covered` | 2026-12-10 03:21 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L221) |
| CLIP-07 | 붙여넣기 미리보기(유령 블록) | `ClipboardGhostStoreTest` | 2026-12-12 15:17 | 2026-12-07 13:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L104) |
| GS-FIRST-11 | 튜토리얼 파트는 선택, 도형, 브러시, 재료·패턴, 클립보드, 명령어·별칭·프리셋(그리고 Axiom 전환)이고 단계마다 ... | `EditorTutorialManagerTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L550) |
| GS-FIRST-12 | 튜토리얼은 파트마다 진행 상태를 기억한다 | `EditorTutorialManagerTest` | 2026-12-12 15:17 | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L551) |
| GS-FIRST-15 | 멀티플레이에서 튜토리얼 결과는 고스트 블록으로만 보이고 월드에 쓰지 않는다(`buildpali.tutorial.apply... | `EditorTutorialManagerTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L554) |
| GS-FIRST-18 | `buildpali.tutorial.apply`(기본 OP 레벨 4)가 있는 플레이어는 서버에서도 튜토리얼 결과를 월드에 쓴다 | `EditorTutorialManagerTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L557) |
| GS-LAYOUT-01 | 처음 배치의 왼쪽 도크는 위에서부터 재료 칸, 명령 카테고리, 동적 바로가기, 도구 옵션이다 | `EditorWorkspaceLayoutTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L160) |
| GS-LAYOUT-03 | 좌측·상단 작업 블록(재료 칸·명령 카테고리·동적 바로가기·도구 옵션)은 레이아웃 편집에서 표시 여부, 배치 슬롯(좌측 ... | `EditorWorkspaceLayoutTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L162) |
| GS-LAYOUT-05 | 동적 바로가기는 처음에 비어 있고 빈 상태 안내만 보인다 | `EditorWorkspaceLayoutTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L164) |
| GS-LAYOUT-07 | 도구 옵션 위치는 설정에서 좌측 도크 인라인(기본), 상단 컨텍스트 바, 뷰포트 플로팅 창, 우측 도크 하단 중에서 고른다 | `EditorWorkspaceLayoutTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L166) |
| GS-NARROW-01 | 에디터 배율은 Minecraft GUI 배율과 따로이고 1.0~4.0 소수 배율이다 | `EditorGuiScaleTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L574) |
| GS-NARROW-02 | 자동 배율은 논리 화면 960×540 이상을 목표로, 못 되면 최소 640×360을 목표로 고른다 | `EditorGuiScaleTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L575) |
| GS-NARROW-03 | 도크 폭은 130~360이고 뷰포트는 최소 160을 남긴다 | `ImGuiLayoutStateTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L576) |
| GS-NARROW-04 | 논리 폭이 720보다 좁으면 도크는 한 번에 하나만 펼쳐진다(한쪽을 열면 반대쪽이 접힘) | `ImGuiLayoutStateTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L577) |
| GS-NARROW-05 | 창은 뷰포트보다 커지지 않고, 뷰포트가 좁으면 뷰포트를 덮는 크기로 열린다 | `ImGuiWindowManagerTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L578) |
| GS-PERM-06 | 서버는 접속할 때와 권한·땅 보호 설정이 바뀔 때 권한 요약을 보내고, 클라이언트는 받은 요약대로 노드마다 허용을 판정한다 | `ClientPermissionStoreTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L499) |
| GS-PROT-09 | 땅 보호가 켜진 서버에서는 `buildpali.tutorial.apply` 없이도 튜토리얼이 실제로 쓰고, 쓰기는 평소 ... | `EditorTutorialManagerTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L514) |
| GS-VIEW-03 | 탭을 끌어서 순서를 바꾼다 | `SavedViewStoreTest` | 2026-12-12 15:17 | 2026-12-09 13:25 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L679) |
| GS-VIEW-06 | 시점은 위치·방향·차원과 보이기 레이어(단면 보기 높이, 메모, 선택·고스트, 대칭면)를 함께 저장한다 | `SavedViewStoreTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L682) |
| GS-WIN-01 | 위에 뜨는 화면의 종류는 위 표대로다: 명령 팔레트·선택기·클립보드 기록·섹션 팝업은 팝업, 설정·마스크 조립·스키매틱 ... | `EditorScreenIdTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L438) |
| GS-WIN-08 | 새 창은 앞 창과 겹치지 않게 조금씩 비켜 열린다 | `ImGuiWindowManagerTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L445) |
| GS-WIN-10 | 설정 "닫을 때 열려 있던 창 다시 열기"(테마 페이지)를 켜면 에디터를 다시 열 때 그 창들이 다시 열린다 | `ImGuiWindowManagerTest` | 2026-12-12 15:17 | 2026-12-12 14:34 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L447) |
| GS-WIN-11 | 다시 연 창은 설정과 상관없이 마지막 위치에 열린다 | `ImGuiWindowManagerTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L448) |
| GUI-14 | 단면 보기 | `world.slice_rules`, `SliceLayoutTest` | 2026-12-12 15:17 | 2026-12-04 20:55 | [docs/FEATURES.md](../../docs/FEATURES.md#L223) |
| ADM-CFG-01 | `selections.json`은 최근 30일 안에 저장된 플레이어 선택만, 최신 1000명분까지 남기고 나머지는 버린다 | `SelectionPersistenceKeepTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L730) |
| ADM-LAND-02 | 켜져 있으면 편집이 플레이어가 수정할 수 없는 블록을 건너뛰고 그 개수를 세며, 건너뛴 블록은 되돌리기 기록에 넣지 않는다 | `LandProtectionGuardTest` | 2026-12-12 18:49 | 2026-12-12 15:10 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L709) |
| ADM-PERM-05 | `permissions.csv`는 서버 시작 때 읽으며, 주석과 잘못된 줄은 건너뛴다 | `PermissionMapperTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L699) |
| AI-01 | 계획·승인·거절·되돌리기 | `ModuleCommandsTreeTest`, `AgentToolLoopTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/FEATURES.md](../../docs/FEATURES.md#L239) |
| AI-03 | 건축 평가기(편향 완화) | `AntiBiasBuildEvaluatorTest`, `AestheticEvaluatorTest` | 2026-12-12 18:49 | 2026-11-13 16:36 | [docs/FEATURES.md](../../docs/FEATURES.md#L241) |
| AI-04 | 구조 무결성 검사 | `StructuralIntegrityValidatorTest`, `McpPelicanBenchmarkTest` | 2026-12-12 18:49 | 2026-11-24 18:07 | [docs/FEATURES.md](../../docs/FEATURES.md#L242) |
| AI-05 | 피드백·학습 | `FeedbackLoopTest` | 2026-12-12 18:49 | 2026-11-19 14:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L243) |
| AI-06 | AI가 실행한 명령의 완료와 실패를 편집 ID로 판정(편집이 끝나야 다음 명령, 작업 안의 거절·취소·시간 초과는 실패) | `EditWatchTest`, `HistoryAwareBatchQueueEditEventsTest`, `ai.runner_reports_failures` | 2026-12-12 18:49 | 2026-12-12 18:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L244) |
| BRG-BIND-01 | 브러시는 플레이어와 아이템 종류마다 따로 걸리고, 아이템을 바꿔 들면 그 아이템의 브러시가 쓰인다 | `BrushSystemTest` | 2026-12-12 18:49 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L673) |
| BRG-BIND-02 | 한 플레이어가 브러시를 건 아이템이 10개면 새 아이템에는 걸지 않고 알리지만, 이미 건 아이템의 브러시는 바꿀 수 있다 | `BrushSystemTest` | 2026-12-12 18:49 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L674) |
| BRG-CYL-01 | 원기둥 브러시는 반지름과 높이의 원기둥을 놓고, `h`를 붙이면 옆면 껍질만 놓는다 | `BrushSystemTest` | 2026-12-12 18:49 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L632) |
| BRG-GRAV-01 | 중력 브러시는 반지름 안에서 떠 있는 블록을 순서를 지켜 아래 바닥까지 떨어뜨리고, 이미 바닥에 닿은 기둥은 그대로 둔다 | `GravityBrushTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L645) |
| BRG-SPH-01 | 구 브러시는 클릭한 블록을 중심으로 반지름 안을 재료로 채우고, `h`를 붙이면 껍질만 놓는다 | `BrushSystemTest` | 2026-12-12 18:49 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L631) |
| BRG-USE-04 | `/bp tool none`은 손에 든 아이템의 브러시를 풀고, 그 아이템은 다시 평소대로 동작한다 | `BrushSystemTest` | 2026-12-12 18:49 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L625) |
| CLG-FLIP-01 | `/bp clip flip`은 north/south면 남북, up/down이면 위아래, east/west면 동서로, `m... | `ClipboardTransformTest`, `ClipboardFlipDirectionTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L576) |
| CLG-ROT-02 | 90도 단위가 아닌 각도는 회전한 각 칸이 가장 가까운 원래 칸을 가져와 다시 찍는다 | `ClipboardFreeRotationTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L575) |
| CLG-XFORM-01 | 회전·뒤집기 같은 변환은 지금 클립보드에 이어서 적용되어 누적된다 | `ClipboardTransformTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L612) |
| CMD-AI-03 | `ai module list/info/run/rununtil`과 `ai pipeline list/run/rununtil/... | `ModuleCommandsTreeTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L459) |
| CMD-AI-04 | `ai prompts list/reload/show/reset`으로 모듈 프롬프트를 보고 다시 읽는다 | `ModuleCommandsTreeTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L460) |
| CMD-AI-MCP-03 | `ai mcp trace [on/off]`는 로컬 트레이스 기록을 보여 주거나 켜고 끈다 | `FabricMcpServiceTest` | 2026-12-12 18:49 | 2026-11-19 17:53 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L486) |
| CMD-CLIP-09 | `clip flip`은 z/north/south면 남북, y/up/down이면 상하, x/east/west면 동서, me... | `ClipboardFlipDirectionTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L228) |
| CMD-COORD-REF-01 | `at=`과 `box=`의 각 좌표는 실행자의 현재 `pos1` 또는 `pos2`를 참조할 수 있다. 참조한 점만 지정되... | `BoxOptionTest` | 2026-12-12 18:49 | 2026-12-12 14:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L191) |
| CMD-EDIT-04 | `edit overlay <패턴>`은 각 기둥의 맨 위 블록 바로 위에 패턴을 한 겹 놓는다 | `SelectionAndEnvCommandsTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L63) |
| CMD-EDIT-09 | `edit center`는 선택 영역 가운데 블록(짝수 길이 축에서는 2칸)을 채운다 | `SelectionAndEnvCommandsTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L80) |
| CMD-EDIT-18 | `edit green`은 노출된 흙을 잔디로, `edit snow`는 노출된 표면에 눈 한 겹, `edit thaw`는 ... | `SelectionAndEnvCommandsTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L104) |
| CMD-EDIT-27 | `edit remap material <원재질> <대상재질>`은 원본 재질 계열의 블록을 대상 계열의 같은 역할로 바꾼다... | `MaterialRemapperTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L123) |
| CMD-EDIT-CAVES-01 | `edit caves [0.1~1.0, 기본 0.5] [seed=<정수>] [mask=] [box=]`는 선택 영역의 고... | `CavesAndOreCommandTest`, `OptionsSiblingOrderingTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L165) |
| CMD-EDIT-CAVES-02 | 같은 `seed=`와 밀도면 같은 자리에 같은 동굴이 생긴다. 시드를 주지 않으면 무작위로 고르고 결과 메시지에 적는다 | `CavesAndOreCommandTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L166) |
| CMD-EDIT-DEFORM-01 | `edit deform`은 `is()`를 거절한다(월드가 없고, 깎기 모드는 못 읽는 칸을 지우므로) | `ExpressionWorldFunctionsTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L152) |
| CMD-EDIT-LAYERS-01 | `edit layers`는 `시작Y..끝Y 패턴` 항목마다 그 Y 범위를 채우고, 양 끝을 포함한 음수 Y도 허용한다. ... | `SelectionAndEnvCommandsTest`, `OptionsSiblingOrderingTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L131) |
| CMD-EDIT-NOISE-01 | `edit noise <타입> [0.01~100, 기본 1.0]`는 선택 영역 지표를 노이즈로 올리고 내린다. seed와... | `SelectionAndEnvCommandsTest`, `OptionsSiblingOrderingTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L137) |
| CMD-EDIT-ORE-01 | `edit ore <패턴> <1~64> [1~256, 기본 1] [mask=] [box=]`은 선택 영역의 고체 블록 속... | `CavesAndOreCommandTest`, `OptionsSiblingOrderingTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L158) |
| CMD-EXPR-01 | 식의 `simplex`·`perlin`·`ridged`·`voronoi(x,y,z)`는 0~1이고 같은 점에서 늘 같은 ... | `ExpressionWorldFunctionsTest` | 2026-12-12 18:49 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L149) |
| CMD-EXPR-02 | 식의 `is('마스크', dx, dy, dz)`는 지금 블록에서 그만큼 떨어진 블록이 마스크에 맞으면 1이다. 마스크 식... | `ExpressionWorldFunctionsTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L150) |
| CMD-EXPR-03 | 스크립트 브러시의 `is()`는 클릭한 자리 주변의 월드를 읽고, 같은 획에서 놓은 블록은 읽지 않는다 | `ScriptBrushWorldTest` | 2026-12-12 18:49 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L151) |
| CMD-GEN-07 | `gen tree <타입> [at=x,y,z] [salt=<시드>]`는 13가지 나무를 플레이어 위치나 좌표에 기른다 | `TreeShapeGeneratorTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L265) |
| CMD-GEN-MAZE-02 | 옵션은 순서가 자유롭고, 블록 자리 입구는 음수 좌표도 받으며, 조준점 `x y z`는 맨 끝에 온다 | `MazeSelectionCommandTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L241) |
| CMD-GEN-MAZE-03 | `-a`는 7가지 알고리즘. 원형·잘린 선택 모양·여러 층에서 div/eller/bsp는 dfs로 만들고 결과 메시지에 적는다 | `MazeStyleTest`, `MazeCutAndPathTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L242) |
| CMD-GEN-MAZE-08 | `-b`는 막다른 곳을 그 비율만큼 뚫어 순환 길을 만든다(기본 0) | `MazeExtrasTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L247) |
| CMD-GEN-MAZE-13 | 순환 길(`-b`)이 없으면 모든 방이 정확히 한 길로 이어진다(여러 층 포함) | `PolarMazeTest`, `MazeLevelsTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L252) |
| CMD-MASK-02 | 마스크는 마인크래프트 표기(블록 ID, `#태그`, `[상태]`)에 논리 연산(또는, 그리고 `&`, 배타적 또는 `^`... | `MaskTest`, `MaskPatternSyntaxTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L173) |
| CMD-MASK-03 | `y>`, `y<`, `y=a..b` 높이 마스크. `y>64`는 64 초과, `y<128`은 미만 | `MaskTest`, `MaskPatternSyntaxTest` | 2026-12-12 18:49 | 2026-12-12 18:24 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L174) |
| CMD-MASK-05 | WorldEdit/FAWE 마스크 표기는 `/bp`에서 바꿔 쓴 표기를 보여 주며 거절되고, `we_compat`의 `w... | `MaskTest`, `FaweMaskSyntaxTest`, `AliasArgsTest` | 2026-12-12 18:49 | 2026-12-12 18:24 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L176) |
| CMD-NEAR-08 | `near replace`에서 `existing()`과 `!air()`는 모든 공기 변종을 제외한다. 원본 필터 또는 대... | `UtilEditEngineTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L352) |
| CMD-OBJECT-04 | `object rotate <-360~360> [x/y/z]`는 방향 속성까지 돌리고(기본 y), `object flip... | `VoxelObjectModifierTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L437) |
| CMD-OBJECT-06 | `object delete`는 객체를 공기로 바꾸고, `object replace <from> <to>`는 객체 안의 블... | `VoxelObjectModifierTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L439) |
| CMD-OBJECT-07 | `object recipe repeat <1~100>`은 객체 배치 레시피를 반복한다 | `VoxelObjectModifierTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L440) |
| CMD-PAT-01 | 패턴은 블록 ID(네임스페이스·모드 블록 포함), 쉼표 목록(균등), `weight(수,패턴)`(가중치)을 받는다 | `MaskPatternSyntaxTest`, `FawePatternSyntaxTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L316) |
| CMD-PAT-04 | 사용자 함수는 `mask`, `pattern`, `number`, `position`, `offset`을 인자와 반환 타... | `UserFunctionsTest` | 2026-12-12 18:49 | 2026-12-12 18:24 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L329) |
| CMD-PAT-05 | 숫자 식은 사칙연산과 괄호, 오프셋은 합·차·부호 반전·정수 배율을 지원한다. x/y/z는 위치·오프셋의 성분을 숫자로 ... | `UserFunctionsTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L330) |
| CMD-READ-01 | 이웃 칸을 읽는 마스크·패턴(`#surface`, `>stone` 같은 인접·오프셋 마스크, 경사·각도 마스크, `is(... | `NeighbourReadOrderTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L72) |
| CMD-READ-02 | 이웃을 읽는 편집은 영역 전체를 정한 뒤에 쓰므로, 바꿀 칸이 상한(200만 칸)을 넘으면 아무것도 쓰지 않고 거절한다 | `NeighbourReadOrderTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L73) |
| CMD-SEED-01 | 무작위로 고르는 패턴(섞기 목록, `weight`, `scatter`, `spread` 무리, `hotbar()`)은 칸... | `PatternDeterminismTest`, `FawePatternSyntaxTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L67) |
| CMD-SEED-02 | 편집·도형 명령은 `seed=<정수>`를 받아 무작위 패턴에 그 시드를 준다. 같은 시드로 다시 실행하면 같은 결과가 나... | `CommandSeedTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L68) |
| CMD-SELECTION-09 | `selection fuzzy [max]`는 이어진 같은 블록을 선택한다(기본 50,000, 최대 500,000) | `FuzzySelectorOptionsTest` | 2026-12-12 18:49 | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L336) |
| CMD-SELECTION-COUNT-01 | `selection count <블록>`은 선택 영역의 그 블록 수, `selection distr`는 종류별 분포를 많... | `SelectionAndEnvCommandsTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L49) |
| CMD-SHAPE-04 | 블록 자리에는 패턴, `$변수`, 상태가 붙은 블록, 옛 숫자 ID를 쓸 수 있다 | `ShapeBlockResolverTest` | 2026-12-12 18:49 | 2026-12-06 03:38 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L192) |
| CMD-SHAPE-07 | `shape pyramid <패턴> <밑변> [height=1~500]`은 높이를 따로 받고, 없으면 밑변과 같다 | `CavesAndOreCommandTest`, `OptionsSiblingOrderingTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L195) |
| CMD-SYS-ALIAS-05 | 별칭은 재시작 후에도 남는다 | `AliasStoreTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L281) |
| CMD-SYS-ARGS-01 | 명령 속 `$이름`은 `sys args add`로 정한 값으로 바뀐다. 단어 안에서도 되고 `[n]`은 n번째, `?`는... | `ArgsServiceTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L415) |
| CMD-SYS-ARGS-02 | 변수는 `config/buildpali_args.json`에 저장되어 재시작 후에도 남는다 | `ArgsServiceTest` | 2026-12-12 18:49 | 2026-12-07 13:43 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L416) |
| CMD-SYS-MACRO-01 | `sys macro record <이름>` 뒤의 명령이 `stop`까지 기록되고 `play`로 재생된다. 기록한 매크로는... | `MacroStorageTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L391) |
| CMD-SYS-PRESET-01 | `config/buildpali/presets/`의 팩 JSON은 별칭으로 읽히고 `sys preset list`에 나온... | `CommandAliasRegistryTest`, `PresetCommandsTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L282) |
| CMD-SYS-SEARCHITEM-01 | `sys searchitem <검색어> [페이지]`는 정확히 맞는 것을 먼저 놓고 페이지로 나눠 보여 준다 | `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L182) |
| GEN-03 | 피라미드 | `ShapeBlockResolverTest` | 2026-12-12 18:49 | 2026-12-12 14:43 | [docs/FEATURES.md](../../docs/FEATURES.md#L85) |
| GEN-04 | 식으로 생성 | `ExpressionParserTest`, `DeformExpressionTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L86) |
| GEN-07 | 나무 모양 생성 | `TreeShapeGeneratorTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L89) |
| GEN-10 | 구조 레시피(기둥·아치·나선) | `StructureRecipesTest` | 2026-12-12 18:49 | 2026-12-07 20:31 | [docs/FEATURES.md](../../docs/FEATURES.md#L92) |
| GS-PRESET-03 | 사용자 프리셋과 배포용 프리셋은 같은 JSON 형식(`buildpali_presets`, 종류별 칸 patterns·ma... | `PresetPackManagerTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L53) |
| GS-PRESET-04 | 지금의 별칭 내보내기 파일(`buildpali_aliases`)도 프리셋 묶음으로 그대로 가져온다 | `PresetPackManagerTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L54) |
| GS-PRESET-05 | 프리셋 폴더(`config/buildpali/presets/`)에 넣은 파일을 읽는다 | `PresetPackManagerTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L55) |
| GS-PRESET-11 | 묶음 단위로 끄거나 지울 수 있고, 끈 묶음의 패턴은 찾아지지 않으며 다시 읽어도 꺼진 채로 남는다 | `PresetPackManagerTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L61) |
| GS-PRESET-12 | 가져올 때 같은 이름이 있으면 덮어쓰지 않고 충돌로 알려 묻는다 | `PresetPackManagerTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L62) |
| GS-PRIN-06 | 별칭은 타입 있는 인자 자리(`{radius:int=8}`)를 받아 채우고, 빠진 인자는 기본값을 쓴다 | `AliasArgsTest` | 2026-12-12 18:49 | 2026-12-12 18:24 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L50) |
| GS-PROT-02 | 땅 보호가 켜지면 편집은 그 플레이어가 지을 수 없는 블록만 건너뛰고, 작업 전체를 거절하지 않는다 | `LandProtectionGuardTest` | 2026-12-12 18:49 | 2026-12-12 15:10 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L507) |
| GS-PROT-03 | 실행 취소 기록에는 실제로 바뀐 블록만 남는다 | `LandProtectionGuardTest` | 2026-12-12 18:49 | 2026-12-12 15:10 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L508) |
| GS-PROT-05 | 어댑터가 없거나 보호 모드가 답하지 않으면 편집을 잘라 내지 않는다 | `LandProtectionGuardTest` | 2026-12-12 18:49 | 2026-12-04 20:55 | [docs/guides/gui-development/GUI_SCREEN_SPEC.md](../../docs/guides/gui-development/GUI_SCREEN_SPEC.md#L510) |
| HIS-02 | 기록 지우기 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L125) |
| HIS-06 | 변경 묶음 저장 | `ChangeSetImplTest`, `BlockChangeTableTest` | 2026-12-12 18:49 | 2026-12-12 15:10 | [docs/FEATURES.md](../../docs/FEATURES.md#L129) |
| MCP-01 | 선택 읽기·쓰기 | `McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L254) |
| MCP-02 | 영역 요약 읽기 | `McpToolServerTest`, `McpSchemaContractTest`, `McpGoldenEvaluationTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L255) |
| MCP-03 | 영역 분석 | `McpToolServerTest`, `McpSchemaContractTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L256) |
| MCP-04 | 편집 제안·미리보기 | `McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`, `McpPelicanBenchmarkTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L257) |
| MCP-05 | 승인된 제안 적용·버리기 | `McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`, `McpGoldenEvaluationTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L258) |
| MCP-06 | 클립보드 | `McpToolServerTest`, `McpSchemaContractTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L259) |
| MCP-07 | 히스토리(`mcp:` 출처) | `McpToolServerTest`, `McpSchemaContractTest`, `McpGoldenEvaluationTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L260) |
| MCP-08 | 명령 목록·실행(명세에서 스키마 생성) | `McpToolServerTest`, `McpSchemaContractTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L261) |
| MCP-09 | 구조 결과와 편집 ID(반환값 0 이하는 실패, 되돌리기는 되돌린 편집 ID를 가리킴, 기록에도 같은 결과) | `McpToolServerTest`, `HistoryAwareBatchQueueEditEventsTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L262) |
| NF-01 | 권한 노드(서버 권한 체계와 같은 규칙) | `PermissionMapperTest` | 2026-12-12 18:49 | 2026-12-09 23:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L270) |
| NF-10 | AI 편집 승인·권한·기록(MCP 보안 경계) | `McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`, `McpGoldenEvaluationTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L279) |
| REG-03 | 덮기·가운데 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L68) |
| REG-12 | 편집 작업 순서와 대기 | `BatchQueuePackedTest`, `HistoryAwareBatchQueueSplitTest` | 2026-12-12 18:49 | 2026-12-12 14:46 | [docs/FEATURES.md](../../docs/FEATURES.md#L77) |
| SC-02 | 별칭·매크로 | `AliasArgsTest`, `CommandAliasRegistryTest`, `MacroStorageTest` | 2026-12-12 18:49 | 2026-12-12 18:24 | [docs/FEATURES.md](../../docs/FEATURES.md#L201) |
| SC-03 | 명령 인자 검사·자동 완성 | `CommandSpecValidationTest`, `CommandModelContractTest`, `CommandRegistryImplTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/FEATURES.md](../../docs/FEATURES.md#L202) |
| SEL-04 | 선택 정보 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L54) |
| SEL-05 | 청크 선택 | `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L55) |
| SEL-10 | 선택 저장·유지 | `SelectionPersistenceKeepTest`, `SelectionStorageTest` | 2026-12-12 18:49 | 2026-12-04 22:17 | [docs/FEATURES.md](../../docs/FEATURES.md#L60) |
| SELG-CON-01 | `/bp selection contract`는 그 방향의 면을 안쪽으로 당기되 반대편 면을 넘지 않아 선택이 뒤집히지 않는다 | `SelectionExpandContractTest` | 2026-12-12 18:49 | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L511) |
| SELG-EXP-01 | `/bp selection expand <거리> <방향>`은 그 방향의 면만 바깥으로 옮기며, pos1과 pos2 중 어... | `SelectionExpandContractTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L508) |
| SELG-KEEP-01 | 구·원통·다각형 선택을 확장·축소·이동해도 모양이 유지된 채 새 상자에 맞춰진다 | `FittedRegionTest` | 2026-12-12 18:49 | 2026-11-30 16:34 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L514) |
| SELG-ORDER-01 | pos1과 pos2 중 어느 쪽이 작은 좌표여도 선택 상자와 그 조작 결과는 같다 | `SelectionExpandContractTest` | 2026-12-12 18:49 | 2026-12-08 02:27 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L542) |
| SELG-PAT-01 | 쉼표로 나열한 블록은 같은 확률로, `weight(수,블록)`을 붙인 블록은 그 비율로 섞여 놓인다 | `FawePatternSyntaxTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L535) |
| SELG-STORE-01 | 선택은 플레이어마다 따로 저장되고, 다시 접속하거나 서버를 재시작해도 복원된다 | `SelectionStorageTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/spec/USER_OPERATIONS.md](../../docs/spec/USER_OPERATIONS.md#L541) |
| TL-05 | 채우기 도구 | `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-12 18:28 | [docs/FEATURES.md](../../docs/FEATURES.md#L168) |
| UT-05 | 눈·녹이기·풀 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-09 17:18 | [docs/FEATURES.md](../../docs/FEATURES.md#L180) |
| UT-07 | 계산기 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L182) |
| UT-09 | 청크 정보 | `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L184) |
| UT-10 | 아이템 찾기 | `ChunkAndToolCommandsTest` | 2026-12-12 18:49 | 2026-12-09 13:25 | [docs/FEATURES.md](../../docs/FEATURES.md#L185) |

## 의심 신호

실패가 아니라 다시 볼 곳입니다. 관련 코드의 첫 번째가 주인(규칙이 정해지는 곳)입니다.

| 항목 | 신호 | 위치 |
|---|---|---|
| REG-02 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection` |
| REG-11 | 같은 패키지에 관련 파일 4개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation` |
| HIS-06 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/history` |
| MP-05 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern` |
| BR-03 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/brush` |
| BR-08 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/brush` |
| BR-10 | 같은 패키지에 관련 파일 4개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/brush` |
| BR-12 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/brush` |
| TL-02 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/event` |
| UT-01 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor` |
| UT-05 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection` |
| TER-01 | 같은 패키지에 관련 파일 6개 — 규칙이 겹쳤을 수 있음 | `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush` |
| TER-02 | 모듈 3개에 걸침 — 명세 줄을 나눌 후보 | api, core, terrain |
| AI-06 | 모듈 3개에 걸침 — 명세 줄을 나눌 후보 | ai, api, core |
| MCP-04 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp` |
| NF-04 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command` |
| NF-06 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation` |
| NF-09 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai` |
| NF-10 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp` |
| NF-11 | 같은 패키지에 관련 파일 24개 — 규칙이 겹쳤을 수 있음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin` |
| GS-PRESET-02 | 같은 패키지에 관련 파일 7개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels` |
| GS-PRESET-09 | 같은 패키지에 관련 파일 7개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels` |
| GS-GHOST-01 | 같은 패키지에 관련 파일 4개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render` |
| GS-GHOST-02 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render` |
| GS-FIRST-21 | 같은 패키지에 관련 파일 7개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels` |
| GS-NARROW-09 | 같은 패키지에 관련 파일 45개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render` |
| GS-NARROW-09 | 같은 패키지에 관련 파일 11개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative` |
| GS-NAME-03 | 같은 패키지에 관련 파일 4개 — 규칙이 겹쳤을 수 있음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories` |
| GS-ENT-01 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/gizmo` |
| GS-WORLD-01 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui` |
| CMD-PERM-02 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/io` |
| CMD-HELP-01 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories` |
| CMD-SEED-01 | 같은 패키지에 관련 파일 8개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern` |
| CMD-EDIT-18 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection` |
| CMD-MASK-02 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask` |
| CMD-MASK-04 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask` |
| SELG-PAT-01 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern` |
| ADM-PERM-03 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories` |
| ADM-CFG-04 | 같은 패키지에 관련 파일 3개 — 규칙이 겹쳤을 수 있음 | `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation` |
| CMD-SELECTION-03, CMD-SELECTION-04, CMD-SELECTION-05, CMD-TOOL-GIVE-01, SEL-01, SEL-06, SELG-CLEAR-01, SELG-INFO-01, SELG-POS-01, SELG-POS-02, SELG-POS-03 | 한 파일이 주인인 항목 11개 — 맡은 일이 많음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelCommandExecutor.java` |
| CMD-SELECTION-07, SEL-03, SELG-CON-01, SELG-EXP-01, SELG-EXP-02, SELG-EXP-03, SELG-INSET-01, SELG-ORDER-01, SELG-SHIFT-01 | 한 파일이 주인인 항목 9개 — 맡은 일이 많음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/selection/SelectionOperations.java` |
| CLG-COPY-01, CLG-COPY-02, CLG-COPY-03, CLG-CUT-01, CLG-PASTE-02, CLG-PASTE-03, CLG-PASTE-04, CLIP-01, CLIP-05, CMD-CLIP-02, CMD-CLIP-06, GUI-02, GUI-03 | 한 파일이 주인인 항목 13개 — 맡은 일이 많음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard/ClipboardEngine.java` |
| CLG-APPLY-01, CLG-APPLY-02, CLG-FLIP-01, CLG-ROT-01, CLG-ROT-02, CLG-SCALE-01, CLG-XFORM-01, CLIP-02, CMD-CLIP-09, CMD-EDIT-17 | 한 파일이 주인인 항목 10개 — 맡은 일이 많음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard/ClipboardTransformService.java` |
| CLG-SCHEM-01, CMD-SCHEM-01, CMD-SCHEM-02, CMD-SCHEM-04, CMD-SCHEM-05, CMD-SCHEM-08, SCH-01 | 한 파일이 주인인 항목 7개 — 맡은 일이 많음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/schem/SchemIOCommandHandler.java` |
| CMD-NEAR-01, CMD-NEAR-03, CMD-NEAR-08, UT-02, UT-03, UT-04 | 한 파일이 주인인 항목 6개 — 맡은 일이 많음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/UtilEditEngine.java` |
| GS-LAYOUT-11, GS-NARROW-03, GS-NARROW-04, GS-NARROW-06, GS-NARROW-07, GUI-21 | 한 파일이 주인인 항목 6개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/ImGuiLayoutState.java` |
| MCP-01, MCP-02, MCP-03, MCP-04, MCP-05, MCP-06, MCP-07, MCP-08, MCP-09, NF-10 | 한 파일이 주인인 항목 10개 — 맡은 일이 많음 | `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpToolServer.java` |
| GS-FIND-01, GS-FIND-02, GS-FIND-03, GS-FIND-04, GS-FIND-06, GS-FIND-07, GS-FIND-08, GS-PAL-03, GS-PAL-04, GS-PAL-05, GS-PERM-09, GS-PRIN-02, GS-STAGE-01, GS-STAGE-04, GS-WORLD-07 | 한 파일이 주인인 항목 15개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/palette/PaletteCatalog.java` |
| GS-AREA-01, GS-AREA-03, GS-AREA-04, GS-AREA-06, GS-KEY-01, GS-KEY-02, GS-KEY-03, GS-KEY-04, GS-KEY-05, GS-KEY-06, GS-KEY-08, GS-LAYOUT-08, GS-PAL-01, GS-PAL-02, GS-VIEW-01, GS-VIEW-04, GS-VIEW-05, GS-VIEW-09, GS-VIEW-10 | 한 파일이 주인인 항목 19개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/BuildPaliEditorScreen.java` |
| GS-AREA-02, GS-LAYOUT-01, GS-LAYOUT-03, GS-LAYOUT-05, GS-LAYOUT-06, GS-LAYOUT-07 | 한 파일이 주인인 항목 6개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/EditorWorkspaceLayout.java` |
| GS-ADV-01, GS-ADV-02, GS-AREA-05, GS-DUP-02, GS-DUP-03, GS-DUP-04, GS-DUP-08, GS-ENT-07, GS-ENT-09, GS-ENT-10, GS-FIRST-07, GS-FIRST-22, GS-VIEW-08, GS-WORLD-03, GS-WORLD-04, GS-WORLD-05, GS-WORLD-06, GS-WORLD-08, GS-WORLD-10, GS-WORLD-14 | 한 파일이 주인인 항목 20개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiRightPanels.java` |
| GS-DUP-07, GS-MASK-01, GS-MASK-02, GS-MASK-03, GS-MASK-04, GS-TOOL-01, GS-TOOL-02, GS-WIN-02 | 한 파일이 주인인 항목 8개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiToolOptionsPanel.java` |
| GS-ENT-03, GS-ENT-04, GS-ENT-05, GS-ENT-08, GS-FIRST-01, GS-FIRST-02, GS-FIRST-05, GS-FIRST-06, GS-FIRST-14, GS-FIRST-19, GS-LAYOUT-02 | 한 파일이 주인인 항목 11개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiOverlayPanels.java` |
| GS-DUP-01, GS-DUP-05, GS-DUP-06, GS-DUP-09, GS-ENT-06, GS-LAYOUT-09, GS-LAYOUT-10, GS-WIN-01 | 한 파일이 주인인 항목 8개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/EditorScreenId.java` |
| GS-NARROW-05, GS-OVL-01, GS-OVL-02, GS-OVL-03, GS-OVL-04, GS-WIN-03, GS-WIN-04, GS-WIN-05, GS-WIN-06, GS-WIN-07, GS-WIN-08, GS-WIN-09, GS-WIN-10, GS-WIN-11, GS-WIN-12 | 한 파일이 주인인 항목 15개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/ImGuiWindowManager.java` |
| GS-KEYMAP-04, GS-KEYMAP-06, GS-KEYMAP-07, GS-KEYMAP-08, GS-KEYMAP-09, GS-KEYMAP-10, GS-KEYMAP-12, GS-KEYMAP-13 | 한 파일이 주인인 항목 8개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/EditorKeyActions.java` |
| ADM-PERM-01, ADM-PERM-02, ADM-PERM-03, ADM-PERM-04, ADM-PERM-06, ADM-PERM-08, GS-PERM-04, GS-PERM-05 | 한 파일이 주인인 항목 8개 — 맡은 일이 많음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system/PermissionService.java` |
| GS-FIRST-08, GS-FIRST-09, GS-FIRST-10, GS-FIRST-11, GS-FIRST-12, GS-FIRST-16, GS-FIRST-17, GS-FIRST-20, GS-FIRST-24 | 한 파일이 주인인 항목 9개 — 맡은 일이 많음 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tutorial/EditorTutorialManager.java` |
| CLG-CLEAR-01, CLG-INFO-01, CLG-PASTE-01, CMD-CLIP-01, CMD-CLIP-03, CMD-CLIP-05, CMD-CLIP-08 | 한 파일이 주인인 항목 7개 — 맡은 일이 많음 | `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/clip/BasicClipboardActionHandler.java` |
| CMD-GEN-MAZE-01, CMD-GEN-MAZE-02, CMD-GEN-MAZE-03, CMD-GEN-MAZE-04, CMD-GEN-MAZE-05, CMD-GEN-MAZE-06, CMD-GEN-MAZE-07, CMD-GEN-MAZE-08, CMD-GEN-MAZE-09, CMD-GEN-MAZE-10, CMD-GEN-MAZE-11, CMD-GEN-MAZE-12 | 한 파일이 주인인 항목 12개 — 맡은 일이 많음 | `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/MazeSelectionCommand.java` |

## 파일별 명세

코드 파일을 고치기 전에 그 파일이 지는 명세 항목을 봅니다.

- `3dio/logic/src/main/java/dev/buildpali/io/logic/schematic/LegacySchematicFormat.java` — SCH-03
- `3dio/mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1/BuildPali3dioFabricMod.java` — SCH-02
- `3dio/mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1/SchematicCommands.java` — CMD-SCHEM-02, CMD-SCHEM-07
- `3dio/mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1/format/LegacySchematicIO.java` — SCH-03
- `3dio/mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1/format/LitematicIO.java` — ADM-MOD-02
- `3dio/mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1/format/SpongeSchemIO.java` — SCH-02, SCH-04
- `ai/logic/src/main/java/dev/buildpali/ai/logic/agent/AgentToolLoop.java` — AI-01
- `ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/StructuralIntegrityValidator.java` — AI-04
- `ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/aesthetics/AestheticEvaluator.java` — AI-03
- `ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/evaluation/AntiBiasBuildEvaluator.java` — AI-03
- `ai/logic/src/main/java/dev/buildpali/ai/logic/execution/EditWatch.java` — AI-06
- `ai/logic/src/main/java/dev/buildpali/ai/logic/feedback/ContinuousFeedbackLoop.java` — AI-05
- `ai/logic/src/main/java/dev/buildpali/ai/logic/feedback/FeedbackAnalyzer.java` — AI-05
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpCallerContext.java` — MCP-07, NF-10
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpProposalStore.java` — MCP-04, MCP-05
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpSchemaGenerator.java` — MCP-08
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpServerConfig.java` — CMD-AI-MCP-01
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpStructureIntegrityValidator.java` — AI-04, MCP-04
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpTokenManager.java` — NF-10
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpToolServer.java` — MCP-01, MCP-02, MCP-03, MCP-04, MCP-05, MCP-06, MCP-07, MCP-08, MCP-09, NF-10
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpTraceRecorder.java` — MCP-09
- `ai/logic/src/main/java/dev/buildpali/ai/logic/mcp/McpWorldAccess.java` — MCP-01, MCP-02, MCP-03
- `ai/logic/src/main/java/dev/buildpali/ai/logic/strategy/RealtimeRetrainingEngine.java` — AI-05
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai/AiConfig.java` — AI-02, NF-09
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai/AiConfigLoader.java` — AI-02, NF-09
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai/AiService.java` — NF-09
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai/PlanState.java` — AI-01
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/AiCommands.java` — AI-01, CMD-AI-01, CMD-AI-02, CMD-AI-05, CMD-AI-06, CMD-AI-07
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/ModuleCommands.java` — CMD-AI-03, CMD-AI-04
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/AiAgentHandler.java` — CMD-AI-01
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/AiConfigHandler.java` — AI-02, CMD-AI-06
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/AiHistoryHandler.java` — CMD-AI-05
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/AiMcpHandler.java` — CMD-AI-MCP-01, CMD-AI-MCP-02, CMD-AI-MCP-03
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/AiPlanHandler.java` — AI-01, CMD-AI-02
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/BuildEvaluationHandler.java` — AI-03
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/PipelineSubCommandHandler.java` — CMD-AI-03
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/PromptsSubCommandHandler.java` — CMD-AI-04
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/support/AiCommandRunner.java` — AI-06, CMD-PERM-04
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/mcp/FabricMcpCoreServices.java` — MCP-06, MCP-07, MCP-08
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/mcp/FabricMcpGhostBridge.java` — MCP-04
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/mcp/FabricMcpService.java` — CMD-AI-MCP-01, CMD-AI-MCP-02, CMD-AI-MCP-03, MCP-05, NF-10
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/mcp/FabricMcpWorldAccess.java` — MCP-01, MCP-02
- `api/src/main/java/dev/buildpali/api/clipboard/ClipboardFormats.java` — SCH-01, SCH-02
- `api/src/main/java/dev/buildpali/api/clipboard/schematic/BlockEntityTransformer.java` — SCH-04
- `api/src/main/java/dev/buildpali/api/command/model/CommandSpec.java` — SC-03
- `api/src/main/java/dev/buildpali/api/history/EditEvents.java` — AI-06
- `api/src/main/java/dev/buildpali/api/history/EditIds.java` — MCP-09
- `api/src/main/java/dev/buildpali/api/history/HistoryService.java` — MCP-09
- `api/src/main/java/dev/buildpali/api/maze/MazeGenerator.java` — CMD-GEN-MAZE-03, CMD-GEN-MAZE-04, CMD-GEN-MAZE-06, CMD-GEN-MAZE-08, CMD-GEN-MAZE-12, CMD-GEN-MAZE-13, CMD-GEN-MAZE-14
- `api/src/main/java/dev/buildpali/api/platform/PermissionUtil.java` — ADM-PERM-01, ADM-PERM-06
- `api/src/main/java/dev/buildpali/api/region/BlockSetRegion.java` — SELG-POLY-02
- `api/src/main/java/dev/buildpali/api/region/CylinderRegion.java` — SELG-SHAPE-02
- `api/src/main/java/dev/buildpali/api/region/EllipsoidRegion.java` — SELG-ELLI-01
- `api/src/main/java/dev/buildpali/api/region/FittedRegion.java` — SELG-KEEP-01
- `api/src/main/java/dev/buildpali/api/region/PolygonRegion.java` — SEL-02, SELG-POLY-01
- `api/src/main/java/dev/buildpali/api/region/SphereRegion.java` — SELG-SHAPE-01
- `api/src/main/java/dev/buildpali/api/terrain/noise/PerlinNoise.java` — TER-02
- `api/src/main/java/dev/buildpali/api/terrain/noise/SimplexNoise.java` — TER-02
- `core/logic/src/main/java/dev/buildpali/core/logic/blockentity/BlockEntityPolicy.java` — CMD-PERM-02, CMD-PERM-03
- `core/logic/src/main/java/dev/buildpali/core/logic/blockentity/BlockEntityWriteScope.java` — CMD-PERM-04
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/BlendBrush.java` — BR-12
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/BrushManager.java` — BRG-BIND-01, BRG-BIND-02, BRG-USE-04
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/BrushTransform.java` — BR-11
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/ButcherBrush.java` — BR-07, BRG-BUTCH-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/CatenaryBrush.java` — BR-08
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/ClipboardBrush.java` — BR-02, BRG-CLIP-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/CylinderBrush.java` — BR-01, BRG-CYL-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/DrawBrush.java` — BR-12
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/ErosionBrush.java` — BRG-ERO-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/ExtinguishBrush.java` — BR-07, BRG-EXT-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/FillBrush.java` — BRG-FILL-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/FlattenBrush.java` — BR-03
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/GradientBrush.java` — BRG-GRAD-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/GravityBrush.java` — BR-04, BRG-GRAV-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/HeightmapBrush.java` — BR-09
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/ImageBrush.java` — BR-09
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/LineBrush.java` — BRG-LINE-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/MeltBrush.java` — BR-10
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/MorphBrush.java` — BR-10
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/PaintBrush.java` — BR-05
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/RaiseBrush.java` — BR-03, BRG-RAISE-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/RoughenBrush.java` — BR-10
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/ScatterBrush.java` — BR-06
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/ScriptBrush.java` — CMD-EXPR-03
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/ShatterBrush.java` — BR-10
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/SmoothBrush.java` — BR-03, BRG-SMOOTH-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/SnowBrush.java` — BRG-SNOW-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/SphereBrush.java` — BR-01, BRG-SPH-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/SplatterBrush.java` — BRG-SPLAT-01
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/SplineBrush.java` — BR-08
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/SurfaceSplineBrush.java` — BR-08
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/SweepPath.java` — BR-02
- `core/logic/src/main/java/dev/buildpali/core/logic/brush/WeldBrush.java` — BR-12
- `core/logic/src/main/java/dev/buildpali/core/logic/clipboard/ClipboardImpl.java` — CLIP-01
- `core/logic/src/main/java/dev/buildpali/core/logic/clipboard/transform/ClipboardTransform.java` — CLG-FLIP-01, CLG-ROT-02, CLG-XFORM-01, CLIP-02, CLIP-04
- `core/logic/src/main/java/dev/buildpali/core/logic/command/alias/AliasArgs.java` — CMD-MASK-05, CMD-PERM-05, CMD-SYS-ALIAS-02, GS-PRIN-06, SC-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/alias/CommandAliasRegistry.java` — CMD-SYS-ALIAS-05, CMD-SYS-PRESET-01, GS-FIND-06, GS-PRIN-05, GS-PRIN-06, SC-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/alias/PresetAliasLoader.java` — GS-PRESET-13
- `core/logic/src/main/java/dev/buildpali/core/logic/command/impl/CommandRegistryImpl.java` — SC-03
- `core/logic/src/main/java/dev/buildpali/core/logic/command/parser/CommandArgumentParser.java` — SC-03
- `core/logic/src/main/java/dev/buildpali/core/logic/command/syntax/ArgTypeRegistry.java` — SC-03
- `core/logic/src/main/java/dev/buildpali/core/logic/command/syntax/BoxOption.java` — CMD-COORD-REF-01, CMD-EDIT-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/syntax/CommandTreeLint.java` — CMD-TREE-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/syntax/PosOption.java` — CMD-COORD-REF-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/WorldEditCommands.java` — CMD-PERM-05, CMD-READ-01, CMD-READ-02, CMD-SEED-02, CMD-SEED-04, CMD-SHAPE-05
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/WorldEditCommandsHelper.java` — CMD-EDIT-NOISE-01, CMD-SHAPE-05, CMD-SHAPE-06
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/handler/HistoryCommandHandler.java` — HIS-01, HIS-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/CavesSelectionCommand.java` — CMD-EDIT-CAVES-01, CMD-EDIT-CAVES-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/CenterSelectionCommand.java` — CMD-EDIT-09, REG-03
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/CloneSelectionCommand.java` — CMD-EDIT-14
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/CountSelectionCommand.java` — CMD-SELECTION-COUNT-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/DeformSelectionCommand.java` — CMD-EDIT-28, CMD-EDIT-DEFORM-01, REG-07
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/DistrSelectionCommand.java` — CMD-SELECTION-COUNT-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/FacesSelectionCommand.java` — CMD-EDIT-08, REG-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/FallSelectionCommand.java` — CMD-EDIT-22
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/FloraSelectionCommand.java` — CMD-EDIT-19, REG-10
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/GenerateSelectionCommand.java` — CMD-EDIT-GENERATE-01, GEN-04
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/GreenSelectionCommand.java` — CMD-EDIT-18, UT-05
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/HollowSelectionCommand.java` — CMD-EDIT-11, REG-08
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/LaySelectionCommand.java` — CMD-EDIT-06
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/LayerBands.java` — CMD-EDIT-LAYERS-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/LayersSelectionCommand.java` — CMD-EDIT-LAYERS-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/LineSelectionCommand.java` — CMD-EDIT-10, REG-09
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/MazeSelectionCommand.java` — CMD-GEN-MAZE-01, CMD-GEN-MAZE-02, CMD-GEN-MAZE-03, CMD-GEN-MAZE-04, CMD-GEN-MAZE-05, CMD-GEN-MAZE-06, CMD-GEN-MAZE-07, CMD-GEN-MAZE-08, CMD-GEN-MAZE-09, CMD-GEN-MAZE-10, CMD-GEN-MAZE-11, CMD-GEN-MAZE-12, CMD-GEN-MAZE-13, CMD-GEN-MAZE-14, GEN-08
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/MoveSelectionCommand.java` — CMD-EDIT-12, CMD-EDIT-15, GUI-01, REG-04
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/NaturalizeSelectionCommand.java` — CMD-EDIT-05, REG-05
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/NoiseSelectionCommand.java` — CMD-EDIT-NOISE-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/OreSelectionCommand.java` — CMD-EDIT-ORE-01, TER-03
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/OresSelectionCommand.java` — CMD-EDIT-ORES-01, TER-03
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/OutlineSelectionCommand.java` — REG-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/OverlaySelectionCommand.java` — CMD-EDIT-04, REG-03
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/RemapSelectionCommand.java` — CMD-EDIT-27, CMD-EDIT-29
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/ReplaceSelectionCommand.java` — CMD-EDIT-03, CMD-PERM-05, CMD-READ-01, CMD-SEED-04, REG-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/SelectionCommandContext.java` — CMD-COORD-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/SetSelectionCommand.java` — CMD-EDIT-01, CMD-PERM-05, REG-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/SmoothSelectionCommand.java` — CMD-EDIT-20, REG-05
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/SnowSelectionCommand.java` — CMD-EDIT-18, UT-05
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/StackSelectionCommand.java` — CMD-EDIT-13, REG-04
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/SwapSelectionCommand.java` — CMD-EDIT-26
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/ThawSelectionCommand.java` — CMD-EDIT-18, UT-05
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection/WallsSelectionCommand.java` — CMD-EDIT-08, REG-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/shape/CylinderShapeCommand.java` — GEN-02
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/shape/PyramidShapeCommand.java` — CMD-SHAPE-07, GEN-03
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/shape/SphereShapeCommand.java` — CMD-SHAPE-01, GEN-01
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/shape/TorusShapeCommand.java` — GEN-06
- `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/shape/TreeShapeCommand.java` — CMD-GEN-07, GEN-07
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/FunctionValues.java` — CMD-PAT-04, CMD-PAT-05
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/FuzzySelector.java` — SEL-08
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/NoiseFunctions.java` — CMD-EXPR-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/SimplexNoise.java` — TER-02
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/SnowSmoother.java` — CMD-EDIT-21, REG-05
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/UserFunctions.java` — CMD-PAT-04
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/ValueArithmetic.java` — CMD-PAT-05
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/brush/SphereBrush.java` — BR-01, BRG-SPH-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/AdjacentMask.java` — CMD-MASK-04
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/BlockStateMask.java` — CMD-MASK-02
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/CompositeMask.java` — CMD-MASK-02, CMD-READ-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/ExpressionMask.java` — CMD-EXPR-02
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/FaweMaskSyntax.java` — MP-03
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/MaskBinding.java` — CMD-SEED-04, MP-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/MaskExpressionWorld.java` — CMD-EXPR-02, CMD-EXPR-03
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/MaskFunctions.java` — CMD-MASK-04, CMD-PAT-05
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/MaskParser.java` — CMD-MASK-01, CMD-MASK-02, CMD-MASK-03, CMD-MASK-04, CMD-MASK-05, CMD-PAT-04, CMD-PERM-05, MP-01, MP-03
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/Masks.java` — CMD-MASK-03
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/PercentMask.java` — CMD-SEED-04
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/ReadDistance.java` — CMD-READ-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/mask/WorldEditMasks.java` — CMD-MASK-05
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/AsyncEditSession.java` — CMD-READ-01, CMD-READ-02, NF-05, REG-11
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/BatchBlockWriter.java` — REG-11
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/BatchQueueImpl.java` — ADM-CFG-04, NF-06, REG-12
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/BulkBlockWriter.java` — NF-06, NF-07, REG-11
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/EditSessionSectionFlusher.java` — NF-06, REG-11
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/EditTickBudget.java` — ADM-CFG-04
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/HeldWritesLimitException.java` — CMD-READ-02
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/HistoryAwareBatchQueue.java` — AI-06, NF-03, REG-12
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/PerformanceMonitor.java` — ADM-CFG-04
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/ColorPattern.java` — MP-05
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/GradientPattern.java` — MP-05
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/HotbarPattern.java` — CMD-SEED-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/LinearPattern.java` — CMD-SEED-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/MaskedPattern.java` — CMD-READ-01, CMD-SEED-04
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/PatternFunctions.java` — CMD-PAT-03, MP-04
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/PatternParser.java` — CMD-PAT-01, CMD-PAT-03, CMD-PAT-04, MP-02, MP-04, MP-05, SELG-PAT-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/PositionRandom.java` — CMD-SEED-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/RandomPattern.java` — CMD-SEED-01, SELG-PAT-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/ScatterPattern.java` — CMD-SEED-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/SessionPatternContext.java` — CMD-SEED-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/SpreadPattern.java` — CMD-SEED-01
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/WeightedPattern.java` — CMD-SEED-01, SELG-PAT-01
- `core/logic/src/main/java/dev/buildpali/core/logic/expression/DeformExpression.java` — CMD-EDIT-28, CMD-EDIT-DEFORM-01, REG-07
- `core/logic/src/main/java/dev/buildpali/core/logic/expression/ExpressionParser.java` — CMD-EXPR-01, CMD-EXPR-02, GEN-04, REG-07
- `core/logic/src/main/java/dev/buildpali/core/logic/generator/tree/TreeShapeGenerator.java` — GEN-07
- `core/logic/src/main/java/dev/buildpali/core/logic/history/BlockChangeTable.java` — HIS-06
- `core/logic/src/main/java/dev/buildpali/core/logic/history/ChangeSetImpl.java` — CMD-PERM-04, HIS-06, NF-03
- `core/logic/src/main/java/dev/buildpali/core/logic/history/HistoryServiceImpl.java` — HIS-01, HIS-02, HIS-06, NF-03
- `core/logic/src/main/java/dev/buildpali/core/logic/history/SnapshotManager.java` — CMD-HISTORY-SNAPSHOT-01, HIS-05
- `core/logic/src/main/java/dev/buildpali/core/logic/materials/LegacyIdMetaMapper.java` — SCH-03
- `core/logic/src/main/java/dev/buildpali/core/logic/object/VoxelObjectModifier.java` — CMD-OBJECT-03, CMD-OBJECT-04, CMD-OBJECT-06, CMD-OBJECT-07
- `core/logic/src/main/java/dev/buildpali/core/logic/permission/PermissionMapper.java` — ADM-PERM-04, ADM-PERM-05, NF-01
- `core/logic/src/main/java/dev/buildpali/core/logic/preset/PresetPack.java` — GS-PRESET-03
- `core/logic/src/main/java/dev/buildpali/core/logic/preset/PresetPackCodec.java` — CMD-SYS-PRESET-01, GS-PRESET-03, GS-PRESET-04, GS-PRESET-08
- `core/logic/src/main/java/dev/buildpali/core/logic/preset/PresetPackManager.java` — GS-PRESET-04, GS-PRESET-05, GS-PRESET-07, GS-PRESET-10, GS-PRESET-11, GS-PRESET-12, GS-PRESET-14
- `core/logic/src/main/java/dev/buildpali/core/logic/protection/LandProtectionChecker.java` — GS-PROT-04
- `core/logic/src/main/java/dev/buildpali/core/logic/protection/LandProtectionGuard.java` — ADM-LAND-02, GS-PROT-02, GS-PROT-03, GS-PROT-05
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/BlockText.java` — GUI-10
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/CurveGenerator.java` — GUI-09, REG-09
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/CylinderShape.java` — GEN-02
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/PyramidShape.java` — GEN-03
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/ShapeTransform.java` — CMD-SHAPE-05, CMD-SHAPE-06
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/SphereShape.java` — GEN-01
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/StructureRecipes.java` — GEN-10
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/TorusShape.java` — GEN-06
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/maze/MazeLevels.java` — GEN-08
- `core/logic/src/main/java/dev/buildpali/core/logic/shape/maze/RegionMaze.java` — GEN-08
- `core/logic/src/main/java/dev/buildpali/core/logic/util/ExpressionEvaluator.java` — UT-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/BuildPaliCoreFabricMod.java` — ADM-PERM-01, CMD-PERM-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/CoreLifecycleBootstrap.java` — ADM-PERM-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/LogLevels.java` — ADM-LOG-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/AliasContext.java` — CMD-SYS-ALIAS-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/CommandExecutionHelper.java` — CMD-SEED-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/CommandRegistryState.java` — CMD-SYS-ARGS-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/CommandUtils.java` — CMD-SYS-ALIAS-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/DynamicRootCommandManager.java` — ADM-MOD-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/JobEta.java` — NF-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/JobFootprint.java` — NF-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/PlayerWorkQueue.java` — NF-04, REG-12
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/SchematicManagerState.java` — ADM-CFG-03, ADM-MOD-03, CMD-SCHEM-01, CMD-SCHEM-03, CMD-SCHEM-04, CMD-SCHEM-08, SCH-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/argument/LayerBandsArgument.java` — CMD-EDIT-LAYERS-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/argument/OptionsArgument.java` — CMD-COORD-REF-01, CMD-SEED-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/argument/PatternArgumentType.java` — CMD-PAT-01, CMD-SHAPE-04, MP-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/AliasCommands.java` — CMD-SYS-ALIAS-01, CMD-SYS-ALIAS-03, CMD-SYS-ALIAS-05, GS-NAME-03, GS-PRESET-06, GS-PRESET-08, SC-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/ArgsCommands.java` — CMD-SYS-ARGS-01, GS-NAME-03, GS-NAME-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/BrushBindingHelpers.java` — BR-08, BR-09, BR-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/BrushCommands.java` — ADM-PERM-03, BRG-CYL-01, BRG-RAISE-01, BRG-SIZE-01, BRG-SPH-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/ClipCommands.java` — CLG-COPY-01, CLIP-01, CLIP-05, CMD-CLIP-02, CMD-CLIP-05, CMD-CLIP-08, CMD-CLIP-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/EditCommandExecutors.java` — CMD-EDIT-01, CMD-EDIT-02, CMD-EDIT-03, CMD-EDIT-04, CMD-EDIT-05, CMD-EDIT-09, CMD-EDIT-10, CMD-EDIT-16, CMD-EDIT-17, CMD-EDIT-23, CMD-EDIT-24, CMD-EDIT-25, CMD-EDIT-26, CMD-EDIT-27, CMD-EDIT-CAVES-01, CMD-EDIT-CAVES-02, CMD-EDIT-GENERATE-01, CMD-EDIT-ORE-01, GEN-04, REG-01, REG-02, REG-03, REG-04, REG-06, REG-07, REG-10, UT-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/EditCommands.java` — ADM-PERM-03, CMD-EDIT-01, CMD-EDIT-02, CMD-EDIT-06, CMD-EDIT-07, CMD-EDIT-08, CMD-EDIT-11, CMD-EDIT-12, CMD-EDIT-13, CMD-EDIT-14, CMD-EDIT-15, CMD-EDIT-16, CMD-EDIT-17, CMD-EDIT-19, CMD-EDIT-20, CMD-EDIT-21, CMD-EDIT-22, CMD-EDIT-23, CMD-EDIT-25, CMD-EDIT-29, CMD-EDIT-CAVES-01, CMD-EDIT-GENERATE-01, CMD-EDIT-LAYERS-01, CMD-EDIT-NOISE-01, CMD-EDIT-ORE-01, CMD-EDIT-ORES-01, CMD-HELP-02, CMD-PERM-01, GEN-04, TER-03, UT-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/GenCommands.java` — CMD-PERM-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/HelpCommands.java` — CMD-HELP-01, CMD-HELP-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/HelpDefaultCategories.java` — CMD-HELP-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/HelpPageFormatter.java` — CMD-HELP-01, CMD-HELP-04, CMD-HELP-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/HelpRegistry.java` — CMD-HELP-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/HelpTreeResolver.java` — CMD-HELP-01, CMD-HELP-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/HistoryCommands.java` — CMD-HISTORY-01, CMD-HISTORY-02, CMD-HISTORY-SNAPSHOT-01, HIS-02, HIS-03, HIS-04, HIS-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/JobControlCommands.java` — CMD-SYS-JOB-01, CMD-SYS-JOB-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/MacroCommands.java` — CMD-SYS-MACRO-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/ModCommandRegister.java` — CMD-TREE-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/NavCommands.java` — CMD-NAV-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/PresetCommands.java` — CMD-SYS-PRESET-01, GS-NAME-03, GS-PRESET-07, GS-PRESET-10, GS-PRESET-11, GS-PRESET-12
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/SchemCommands.java` — CLG-SCHEM-01, CMD-SCHEM-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/SchemMaterialsExecutor.java` — CMD-SCHEM-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/SelCommands.java` — ADM-PERM-03, CMD-SELECTION-03, CMD-SELECTION-05, CMD-SELECTION-07, CMD-SELECTION-10, CMD-SELECTION-11, CMD-SELECTION-12, SEL-02, SEL-03, SEL-05, SEL-06, SELG-CHUNK-01, SELG-EXP-01, SELG-POS-01, SELG-POS-02, SELG-WAND-03, UT-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/ShapeCommands.java` — CMD-SHAPE-01, CMD-SHAPE-02, CMD-SHAPE-05, CMD-SHAPE-06, CMD-SHAPE-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/SysCommands.java` — CMD-SYS-01, CMD-SYS-02, CMD-SYS-03, GS-FIND-05, GS-FIRST-20, GS-NAME-03, GS-NAME-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/ToolCommands.java` — CMD-SEED-05, CMD-TOOL-GIVE-01, TL-01, TL-03, TL-05, TL-06, TL-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/UtilCommands.java` — CMD-MASK-01, CMD-NEAR-02, CMD-NEAR-04, CMD-NEAR-07, CMD-SYS-FAST-01, CMD-SYS-SEARCHITEM-01, CMD-SYS-SPEED-01, CMD-WORLD-CHUNKINFO-01, UT-02, UT-03, UT-04, UT-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/UtilSubcommandExecutors.java` — BR-07, CMD-NEAR-04, CMD-SHAPE-03, CMD-SYS-PERF-02, NF-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/clip/BasicClipboardActionHandler.java` — CLG-APPLY-01, CLG-APPLY-02, CLG-CLEAR-01, CLG-COPY-01, CLG-COPY-03, CLG-COPY-04, CLG-FLIP-01, CLG-HIST-01, CLG-HIST-02, CLG-INFO-01, CLG-PASTE-01, CLG-PASTE-02, CLG-PASTE-03, CLG-PASTE-04, CLG-ROT-01, CLG-SCALE-01, CLIP-01, CLIP-02, CLIP-04, CLIP-06, CMD-CLIP-01, CMD-CLIP-03, CMD-CLIP-05, CMD-CLIP-06, CMD-CLIP-08, CMD-CLIP-09, REG-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/clip/EntityClipboardHandler.java` — CLG-COPY-04, CMD-CLIP-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/clip/NamedSlotClipboardHandler.java` — CMD-CLIP-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen/CurveCommandHandler.java` — CMD-GEN-CURVE-01, GUI-09, REG-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen/GenCurveCommandHandler.java` — CMD-GEN-CURVE-01, REG-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen/GenExecutionHelper.java` — CMD-GEN-08, CMD-GEN-MAZE-01, GEN-08, UT-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen/GenMazeAndShapeCommandHandler.java` — CMD-GEN-07, CMD-GEN-MAZE-01, GEN-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen/GenTerrainCommandHandler.java` — CMD-GEN-03, CMD-GEN-08, GEN-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen/GenVanillaStructureCommandHandler.java` — GEN-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen/RecipeCommandHandler.java` — GEN-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/history/HistorySnapshotHandler.java` — CMD-HISTORY-SNAPSHOT-01, HIS-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/history/UnifiedHistoryHandler.java` — CMD-HISTORY-01, CMD-HISTORY-02, HIS-01, HIS-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/object/ObjectModificationCommandHandler.java` — CMD-OBJECT-03, CMD-OBJECT-04, CMD-OBJECT-05, CMD-OBJECT-06, CMD-OBJECT-07, CMD-OBJECT-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/object/ObjectScanCommandHandler.java` — CMD-OBJECT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/object/ObjectSelectionCommandHandler.java` — CMD-OBJECT-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/schem/SchemIOCommandHandler.java` — CLG-SCHEM-01, CMD-SCHEM-01, CMD-SCHEM-02, CMD-SCHEM-03, CMD-SCHEM-04, CMD-SCHEM-05, CMD-SCHEM-08, SCH-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/BrushApplyExecutor.java` — BR-05, BRG-BUTCH-01, BRG-CLIP-01, BRG-GRAV-01, BRG-UNDO-01, BRG-USE-01, BRG-USE-02, CMD-READ-01, CMD-READ-02, CMD-SEED-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/BrushCommandExecutor.java` — BR-01, BR-02, BR-05, BR-11, BRG-BIND-01, BRG-BIND-02, BRG-CLIP-02, BRG-CYL-01, BRG-HIST-01, BRG-SMOOTH-01, BRG-SPH-01, BRG-USE-01, BRG-USE-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/BrushLifecycleHandler.java` — BRG-HIST-01, BRG-INFO-01, BRG-SIZE-01, BRG-USE-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/FeatureBrush.java` — BR-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/NavCommandExecutor.java` — UT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/NavThruHandler.java` — UT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/NavVerticalHandler.java` — UT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/ProceduralBrushHandler.java` — BR-06, BRG-ERO-01, BRG-EXT-01, BRG-FILL-01, BRG-GRAD-01, BRG-GRAV-01, BRG-LINE-01, BRG-RAISE-01, BRG-SNOW-01, BRG-SPLAT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelChunkOperationsHandler.java` — SEL-05, SELG-CHUNK-01, UT-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelCommandExecutor.java` — CMD-SELECTION-03, CMD-SELECTION-04, CMD-SELECTION-05, CMD-TOOL-GIVE-01, SEL-01, SEL-04, SEL-06, SELG-CLEAR-01, SELG-INFO-01, SELG-ORDER-01, SELG-POS-01, SELG-POS-02, SELG-POS-03, SELG-WAND-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelFuzzyHandler.java` — CMD-SELECTION-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelGeometryHandler.java` — CMD-SELECTION-10, SEL-02, SELG-ELLI-01, SELG-SHAPE-01, SELG-SHAPE-02, SELG-SHAPE-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelLassoHandler.java` — SEL-02, SEL-09, SELG-POLY-01, SELG-POLY-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelMaskFilterHandler.java` — SEL-03, SEL-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelStorageHandler.java` — CMD-SELECTION-12, SEL-07, SEL-10, SELG-CLEAR-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SelTransformHandler.java` — CMD-SELECTION-07, CMD-SELECTION-09, CMD-SELECTION-11, CMD-SELECTION-13, CMD-WORLD-CHUNKINFO-01, SEL-03, SEL-05, SEL-08, SELG-CON-01, SELG-EXP-01, SELG-EXP-02, SELG-EXP-03, SELG-INSET-01, SELG-KEEP-01, SELG-SHIFT-01, UT-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SessionEditRunner.java` — CLG-CUT-01, CLG-PASTE-03, CMD-SEED-05, GS-PROT-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/ShapeBiomeGhostHelper.java` — CLIP-07, GEN-05, GUI-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/ShapeBlockResolver.java` — CMD-SHAPE-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/ShapeCommandExecutor.java` — ADM-CFG-04, CMD-COORD-01, CMD-GEN-08, CMD-NEAR-07, CMD-SEED-02, CMD-SHAPE-01, CMD-SHAPE-02, CMD-SHAPE-03, CMD-SHAPE-05, GEN-01, GEN-02, GEN-03, GEN-05, GEN-06, GS-PROT-07, NF-02, NF-05, REG-01, REG-04, SELG-POLY-01, SELG-SHAPE-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/ShapeProgressCoordinator.java` — AI-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/SweepBrush.java` — BR-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/UtilCommandExecutor.java` — CMD-EDIT-24, CMD-MASK-01, CMD-NEAR-01, CMD-NEAR-02, CMD-NEAR-03, CMD-NEAR-05, CMD-NEAR-08, MP-01, SEL-04, UT-02, UT-03, UT-04, UT-06, UT-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/alias/AliasMutationCommandHandler.java` — CMD-SYS-ALIAS-01, CMD-SYS-ALIAS-03, CMD-SYS-ALIAS-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/alias/AliasQueryCommandHandler.java` — CMD-SYS-ALIAS-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/util/UtilAnalysisHandler.java` — CMD-SELECTION-COUNT-01, SEL-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/util/UtilBiomeHandler.java` — UT-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/util/UtilEntityCleanupHandler.java` — CMD-NEAR-05, UT-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/util/UtilPlayerConfigHandler.java` — CMD-SYS-FAST-01, CMD-SYS-SPEED-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/util/UtilSearchItemHandler.java` — CMD-SYS-SEARCHITEM-01, UT-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/queue/PlayerJobControlManager.java` — CMD-SYS-JOB-01, CMD-SYS-JOB-02, GUI-22
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/suggestion/BlockSuggestionProvider.java` — CMD-PAT-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/suggestion/PatternSuggestionProvider.java` — CMD-PAT-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/concurrency/FabricScheduler.java` — NF-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/config/BuildPaliConfig.java` — ADM-CFG-02, ADM-CFG-04, ADM-LAND-01, CLG-COPY-03, GS-PROT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/event/BrushEventHandler.java` — BRG-UNDO-01, BRG-USE-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/event/CompassEventHandler.java` — CMD-NAV-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/event/LongRangeClickHandler.java` — BRG-USE-02, CMD-NAV-01, SEL-01, SELG-WAND-02, TL-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/event/ToolActionExecutors.java` — CMD-SEED-05, TL-01, TL-02, TL-03, TL-04, TL-05, TL-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/event/ToolEventHandler.java` — TL-01, TL-03, TL-04, TL-05, TL-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/event/WandEventHandler.java` — SEL-01, SEL-06, SELG-WAND-01, SELG-WAND-02, SELG-WAND-03, TL-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/io/BlockEntityWriteGate.java` — CMD-PERM-02, CMD-PERM-03, CMD-PERM-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/io/BlueprintThumbnail.java` — SCH-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/io/FabricBulkPlacementHelper.java` — CMD-PERM-02, CMD-PERM-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/io/FabricWorldAccess.java` — ADM-CFG-04, ADM-LAND-02, CMD-PERM-02, CMD-PERM-05, GS-PROT-02, GS-PROT-03, GS-PROT-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/BlockGravityRuleMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/BrushRecipeCaptureMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/BuildPaliMixinPlugin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/ChunkHolderLookupInvoker.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/ChunkLoadRefDebugMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/ChunkUnloadStallDebugMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/ClientConnectionFramingMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/DecoderHandlerMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/HandSwingMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/HeldFeedbackFlushMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/LightingSideEffectMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/MoonriseCameraMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/NeighborUpdateSuppressionMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/NoClipCapabilityMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/NoUpdatesBreakMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/NoUpdatesFlagsMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/NoUpdatesPlaceMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/PhantomCapabilityMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/PlayerInvulnerabilityRuleMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/ScheduledTickSuppressionMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/ScrollSlotMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/ServerChunkLoadingManagerCameraMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/TrampleFarmlandRuleMixin.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/package-info.java` — NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/network/SelectionCustomPayloads.java` — GS-PERM-06, GS-PROT-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/object/VoxelObjectSessionManager.java` — CMD-OBJECT-01, CMD-OBJECT-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/performance/PerformanceMonitor.java` — ADM-CFG-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/BiomeEdits.java` — GEN-05, GUI-11, UT-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/Capabilities.java` — GUI-13
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/CompassService.java` — SELG-POS-02, UT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/DisplayEdits.java` — GUI-15
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/EditLimits.java` — ADM-CFG-02, NF-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/EditOperations.java` — CMD-EDIT-24
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/EditorBrushActionDispatcher.java` — ADM-CFG-02, BR-01, BR-03, BR-04, BR-05, BR-06, BR-12, GUI-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/EditorCameraChunks.java` — GUI-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/EditorEntityActionHandler.java` — UT-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/EditorOpActionDispatcher.java` — GUI-01, GUI-02, GUI-03, GUI-08, GUI-09, GUI-12, GUI-13, GUI-15, HIS-03, SEL-07, SEL-08, SEL-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/EditorSchemActionHandler.java` — SCH-01, SCH-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/FeatureScatter.java` — CMD-NEAR-07, REG-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/Heightmaps.java` — BR-09, CMD-GEN-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/NbtEdit.java` — CMD-PERM-02, CMD-PERM-05, GUI-16
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/RegenEngine.java` — REG-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/ServerEditorActionHandler.java` — GEN-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/ServerPreflightManager.java` — NF-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/SnowSmoothing.java` — REG-05
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/StarlightLightWriter.java` — NF-07, NF-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/SymmetryState.java` — GUI-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/ToolTrace.java` — BRG-USE-02, SELG-WAND-02, TL-02, TL-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/UtilEditEngine.java` — CMD-NEAR-01, CMD-NEAR-03, CMD-NEAR-08, UT-02, UT-03, UT-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/VanillaGeneration.java` — GEN-09
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/WorldRelight.java` — CMD-WORLD-RELIGHT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/brush/BrushHistoryService.java` — BRG-HIST-01, BRG-HIST-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/brush/BrushRecipes.java` — BR-11
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/brush/ServerSculptHandler.java` — GUI-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard/ClipboardEngine.java` — CLG-APPLY-01, CLG-APPLY-02, CLG-COPY-01, CLG-COPY-02, CLG-COPY-03, CLG-CUT-01, CLG-INFO-01, CLG-PASTE-01, CLG-PASTE-02, CLG-PASTE-03, CLG-PASTE-04, CLG-ROT-01, CLG-SCALE-01, CLIP-01, CLIP-02, CLIP-03, CLIP-05, CMD-CLIP-01, CMD-CLIP-02, CMD-CLIP-06, GUI-02, GUI-03, REG-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard/ClipboardHistory.java` — CLG-HIST-01, CLG-HIST-02, CLG-HIST-03, CLG-OWN-01, CLIP-06
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard/ClipboardPool.java` — BRG-CLIP-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard/ClipboardTransformService.java` — CLG-APPLY-01, CLG-APPLY-02, CLG-FLIP-01, CLG-HIST-01, CLG-ROT-01, CLG-ROT-02, CLG-SCALE-01, CLG-XFORM-01, CLIP-02, CLIP-03, CLIP-04, CMD-CLIP-09, CMD-EDIT-17
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard/NamedClipboardStore.java` — CMD-CLIP-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard/ServerClipboardHandler.java` — CLG-CLEAR-01, CLG-OWN-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/history/HistoryBrowse.java` — HIS-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/history/HistoryRollback.java` — HIS-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/history/UnifiedHistoryService.java` — BRG-UNDO-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/macro/ArgsService.java` — CMD-SYS-ARGS-01, CMD-SYS-ARGS-02, GS-PRESET-14, GS-PRIN-03, GS-PRIN-04
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/macro/MacroService.java` — CMD-SYS-MACRO-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/macro/MacroStorage.java` — CMD-SYS-MACRO-01, SC-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/macro/PresetPackService.java` — GS-PRESET-05, GS-PRESET-06, GS-PRESET-14, GS-PRIN-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/selection/SelectionCombine.java` — SEL-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/selection/SelectionOperations.java` — CMD-SELECTION-07, SEL-03, SELG-CON-01, SELG-EXP-01, SELG-EXP-02, SELG-EXP-03, SELG-INSET-01, SELG-ORDER-01, SELG-SHAPE-01, SELG-SHAPE-02, SELG-SHIFT-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/selection/SelectionPersistenceService.java` — ADM-CFG-01, SEL-10, SELG-STORE-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/selection/SelectionService.java` — CLG-COPY-02, SEL-01, SELG-CLEAR-01, SELG-SHAPE-03, SELG-STORE-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/selection/SelectionStorage.java` — SEL-10
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system/FabricLandProtectionService.java` — ADM-LAND-01, ADM-LAND-02, ADM-LAND-03, GS-PROT-01, GS-PROT-02, GS-PROT-04, GS-PROT-05, GS-PROT-06, GS-PROT-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system/LocalizationService.java` — NF-08
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system/PermissionService.java` — ADM-LAND-03, ADM-PERM-01, ADM-PERM-02, ADM-PERM-03, ADM-PERM-04, ADM-PERM-06, ADM-PERM-08, GS-PERM-01, GS-PERM-04, GS-PERM-05, NF-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system/PermissionSyncService.java` — ADM-PERM-07, GS-FIRST-18, GS-PERM-01, GS-PERM-04, GS-PERM-06, GS-PROT-08, NF-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system/SysConfig.java` — ADM-LAND-01, CMD-SYS-01
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system/SysReport.java` — CMD-SYS-03
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/util/DeferredLighting.java` — NF-07
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/util/SideEffects.java` — CMD-SYS-PERF-02
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/world/FabricBlockInfo.java` — CMD-EDIT-27, CMD-EDIT-29
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/world/MinecraftStateTransformer.java` — CLIP-03
- `core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang/en_us.json` — NF-08
- `core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang/ko_kr.json` — NF-08
- `examples/presets/we_compat.json` — GS-PRESET-13
- `gradle/conventions/static-audit.gradle.kts` — CMD-SEED-03, GS-NAME-01
- `gui/common/src/main/java/dev/buildpali/gui/common/search/FuzzyMatcher.java` — GS-FIND-01
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/GuiManager.java` — GS-PERM-02, GS-PERM-03, GS-PERM-10
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/fabric/GuiEventHandler.java` — GS-KEYMAP-02, GS-KEYMAP-03, GS-KEYMAP-04
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/integration/GuiEditorPackets.java` — GS-PERM-10, GS-PRIN-01
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/integration/SelectionCommandHelper.java` — GS-KEYMAP-10
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/autocomplete/BiomeAutocomplete.java` — GUI-11
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/camera/CameraChunkSync.java` — GUI-05
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/camera/EditorCameraManager.java` — GS-KEYMAP-04, GS-KEYMAP-09, GUI-05, GUI-06
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/camera/PrecisionZoom.java` — GS-KEY-10, GS-KEYMAP-11
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/config/EditorBackendSyncManager.java` — AI-02
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/config/EditorConfigPersistenceManager.java` — GS-FIRST-03, GS-FIRST-04, GUI-22
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/creative/BlockHistoryManager.java` — GUI-19
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/creative/PalettePresetManager.java` — GS-PRESET-01, GS-PRESET-02, GS-PRESET-06, GS-PRESET-09, GS-PRIN-03
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/deform/DeformPresetStore.java` — GS-PRESET-01, GS-PRESET-02
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/dock/DockLayoutStore.java` — GUI-21
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/focus/FocusManager.java` — GS-KEYMAP-14
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/gizmo/EntityGizmoController.java` — GS-ENT-01, GS-ENT-02, GUI-15
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/gizmo/EntityGizmoMath.java` — GS-ENT-01, GUI-15
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/gizmo/EntityGizmoRenderer.java` — GS-ENT-01
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/gizmo/SelectionGrabDragController.java` — GUI-01, GUI-02, GUI-03
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/gizmo/SelectionGrabHandler.java` — GS-KEYMAP-08, GS-KEYMAP-12, GUI-01, GUI-02, GUI-04
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/hud/EditorHudRenderer.java` — GS-FIRST-23, GS-GHOST-11
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/i18n/GuiText.java` — GS-FIND-03, NF-08
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/EditorWorkspaceLayout.java` — GS-AREA-02, GS-AREA-05, GS-FIRST-13, GS-FIRST-14, GS-LAYOUT-01, GS-LAYOUT-03, GS-LAYOUT-05, GS-LAYOUT-06, GS-LAYOUT-07
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/ImGuiFontManager.java` — GS-NARROW-08
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/ImGuiInputBridge.java` — GS-KEY-01, GS-KEY-02, GS-KEY-04, GS-KEY-05, GS-KEY-06, GS-KEY-10
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/ImGuiLayoutState.java` — GS-LAYOUT-11, GS-NARROW-03, GS-NARROW-04, GS-NARROW-06, GS-NARROW-07, GS-PAL-04, GS-VIEW-09, GS-VIEW-10, GUI-21
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/ImGuiSceneFramebuffer.java` — GS-WORLD-14
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/ImGuiWindowManager.java` — GS-ENT-02, GS-KEY-01, GS-KEY-03, GS-NARROW-05, GS-NARROW-06, GS-OVL-01, GS-OVL-02, GS-OVL-03, GS-OVL-04, GS-PAL-01, GS-PAL-06, GS-WIN-01, GS-WIN-03, GS-WIN-04, GS-WIN-05, GS-WIN-06, GS-WIN-07, GS-WIN-08, GS-WIN-09, GS-WIN-10, GS-WIN-11, GS-WIN-12, GUI-21
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiLayoutBoard.java` — GS-DUP-07, GS-FIRST-21, GS-LAYOUT-01, GS-LAYOUT-03, GS-PAL-05, GS-PRESET-02, GS-PRESET-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiOverlayPanels.java` — ADM-CFG-04, GS-ENT-02, GS-ENT-03, GS-ENT-04, GS-ENT-05, GS-ENT-06, GS-ENT-07, GS-ENT-08, GS-FIRST-01, GS-FIRST-02, GS-FIRST-03, GS-FIRST-05, GS-FIRST-06, GS-FIRST-09, GS-FIRST-10, GS-FIRST-13, GS-FIRST-14, GS-FIRST-16, GS-FIRST-19, GS-FIRST-21, GS-LAYOUT-02, GS-PRESET-02, GS-PRESET-09, GS-WIN-12
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiRightPanels.java` — GS-ADV-01, GS-ADV-02, GS-AREA-05, GS-DUP-01, GS-DUP-02, GS-DUP-03, GS-DUP-04, GS-DUP-08, GS-ENT-03, GS-ENT-07, GS-ENT-09, GS-ENT-10, GS-FIRST-07, GS-FIRST-21, GS-FIRST-22, GS-LAYOUT-09, GS-LAYOUT-10, GS-LAYOUT-11, GS-PRESET-02, GS-PRESET-09, GS-STAGE-03, GS-VIEW-08, GS-WORLD-02, GS-WORLD-03, GS-WORLD-04, GS-WORLD-05, GS-WORLD-06, GS-WORLD-08, GS-WORLD-10, GS-WORLD-11, GS-WORLD-13, GS-WORLD-14
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiToolOptionsPanel.java` — GS-AREA-02, GS-AREA-04, GS-DUP-07, GS-ENT-10, GS-FIRST-21, GS-LAYOUT-07, GS-MASK-01, GS-MASK-02, GS-MASK-03, GS-MASK-04, GS-PRESET-02, GS-PRESET-09, GS-STAGE-02, GS-STAGE-03, GS-TOOL-01, GS-TOOL-02, GS-WIN-02, GS-WORLD-08
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiToolsetLauncher.java` — GS-FIRST-21, GS-LAYOUT-04, GS-LAYOUT-05, GS-LAYOUT-06, GS-PERM-07, GS-PRESET-02, GS-PRESET-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiWidgets.java` — GS-FIRST-21, GS-KEY-07, GS-KEY-08, GS-KEY-09, GS-MASK-01, GS-MASK-04, GS-PERM-07, GS-PERM-11, GS-PERM-12, GS-PRESET-02, GS-PRESET-09, GS-PRIN-04, GS-STAGE-02, GS-WORLD-05
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/package-info.java` — GS-FIRST-21, GS-PRESET-02, GS-PRESET-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/ActiveToolExecutionHandler.java` — GUI-10, SEL-08
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/BlockEyedropper.java` — GUI-18
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/CapabilityClient.java` — GUI-13
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/ClickInteractionHandler.java` — GUI-07, GUI-18
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/EditorKeyActions.java` — GS-KEYMAP-04, GS-KEYMAP-06, GS-KEYMAP-07, GS-KEYMAP-08, GS-KEYMAP-09, GS-KEYMAP-10, GS-KEYMAP-12, GS-KEYMAP-13, GUI-20, HIS-01
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/MouseInputRouter.java` — GS-OVL-04
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/ScreenLasso.java` — SEL-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/SculptModeHandler.java` — GUI-07
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/ShapedBoxSelect.java` — GUI-04
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/ViewportMouseInteractionHandler.java` — GUI-04
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/mixin/MinecraftClientGuiScaleMixin.java` — GS-NARROW-01
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/panel/ItemPropertiesPanel.java` — GUI-16
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/panel/properties/ItemPropertyValidator.java` — GUI-16
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/pattern/BlockCatalogRegistry.java` — GUI-18
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/pattern/BlockPatternModel.java` — GUI-18
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/AiStructureGhostPreview.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/AlphaOverrideVertexConsumer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/AnnotationRenderer.java` — GS-NARROW-09, GUI-17
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BlockColorHelper.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BlockColorUpload.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BlockFaceTable.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BlockTextureColors.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BlockTintHelper.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BlueprintPreview3DRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BlueprintTextureRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BlueprintThumbnailTexture.java` — GS-NARROW-09, SCH-05
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BrushCircleRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/BuilderGhosts.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/CatenaryCurveRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/ClipboardPasteGhostRenderer.java` — GS-GHOST-01, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/ColoredCubeBatchRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GhostBlockRenderer.java` — CLIP-07, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GhostMesh.java` — GS-GHOST-01, GS-GHOST-06, GS-GHOST-07, GS-GHOST-09, GS-GHOST-10, GS-GHOST-11, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GhostPreviewRenderer.java` — GS-GHOST-01, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GhostRemovals.java` — GS-GHOST-02, GS-GHOST-05, GS-GHOST-09, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GhostSemanticOverlay.java` — GS-GHOST-05, GS-GHOST-07, GS-NARROW-09, GS-PROT-10
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GhostStats.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GradientGhost.java` — GS-GHOST-01, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GuiRenderDispatcher.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/MazePreview.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/MazeSettings.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/PanelContentRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/PlayerMannequinRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/PreviewPalette.java` — GS-GHOST-03, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/RenderingModule.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/RulerLabelRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/SculptPreviewRenderer.java` — GS-GHOST-02, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/SeeThroughLines.java` — GS-GHOST-08, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/SelectionBoxRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/SelectionHandleRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/SelectionSkin.java` — GS-GHOST-03, GS-GHOST-08, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/SlotRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/SymmetryMirrorRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/TextToolPreview.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/ToolTargetPreviews.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/TreePreviewRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/VerificationRenderer.java` — GS-GHOST-02, GS-GHOST-04, GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/VlmCritiqueOverlayRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/ZoomRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/CreativeCategoryManager.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/CreativeInventoryHandler.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/CreativeInventoryRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/CreativeSearchManager.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/EnhancedFeaturePanelManager.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/EnhancedFeaturePanelRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/FeatureWidgetRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/FilterPanelsRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/InteractivePanelsRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/PalettePanelsRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/creative/package-info.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/inventory/PlayerInventoryRenderer.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/inventory/package-info.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/package-info.java` — GS-NARROW-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/BuildPaliEditorScreen.java` — GS-AREA-01, GS-AREA-03, GS-AREA-04, GS-AREA-06, GS-ENT-10, GS-FIND-05, GS-FIRST-08, GS-KEY-01, GS-KEY-02, GS-KEY-03, GS-KEY-04, GS-KEY-05, GS-KEY-06, GS-KEY-07, GS-KEY-08, GS-KEY-10, GS-KEYMAP-01, GS-KEYMAP-05, GS-KEYMAP-14, GS-LAYOUT-08, GS-OVL-01, GS-OVL-02, GS-OVL-04, GS-PAL-01, GS-PAL-02, GS-PAL-03, GS-PRIN-02, GS-VIEW-01, GS-VIEW-02, GS-VIEW-03, GS-VIEW-04, GS-VIEW-05, GS-VIEW-07, GS-VIEW-09, GS-VIEW-10, GS-WIN-06, GS-WIN-07, GS-WIN-10, GS-WORLD-08
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/EditorCameraFlightHandler.java` — GS-KEY-10
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/EditorScreenId.java` — GS-DUP-01, GS-DUP-04, GS-DUP-05, GS-DUP-06, GS-DUP-09, GS-ENT-03, GS-ENT-06, GS-ENT-07, GS-FIND-05, GS-LAYOUT-02, GS-LAYOUT-09, GS-LAYOUT-10, GS-MASK-02, GS-STAGE-04, GS-WIN-01, GS-WIN-02
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/MainScreenCommandRouter.java` — GS-FIND-07, GS-FIRST-22, GS-FIRST-23, GS-FIRST-24, GS-PERM-08, GS-PRIN-01, GS-PRIN-02
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/palette/PaletteCatalog.java` — GS-DUP-06, GS-DUP-09, GS-FIND-01, GS-FIND-02, GS-FIND-03, GS-FIND-04, GS-FIND-06, GS-FIND-07, GS-FIND-08, GS-FIRST-20, GS-PAL-02, GS-PAL-03, GS-PAL-04, GS-PAL-05, GS-PAL-06, GS-PERM-09, GS-PRIN-02, GS-PRIN-05, GS-STAGE-01, GS-STAGE-04, GS-WORLD-07
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/AnnotationStore.java` — GUI-17
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/CapabilityState.java` — GUI-13
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/ClientPermissionStore.java` — ADM-PERM-07, GS-FIRST-15, GS-FIRST-18, GS-PERM-02, GS-PERM-06, GS-PERM-07, GS-PERM-08, GS-PERM-09, GS-PROT-09, GUI-21
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/ClientProtectionStore.java` — GS-GHOST-07, GS-PROT-10
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/ClipboardGhostStore.java` — CLIP-07
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/ClipboardHistoryStore.java` — CLIP-06
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/EditorSettingsState.java` — ADM-CFG-04, GS-FIRST-01, GS-FIRST-03, GS-FIRST-06, GS-FIRST-12, GS-FIRST-23, GS-GHOST-06, GS-GHOST-10, GS-NARROW-08, GS-PAL-06, GS-STAGE-02, GS-STAGE-03, GS-WIN-10
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/EditorState.java` — GS-KEYMAP-13
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/FirstPersonToolMode.java` — GUI-05
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/HistoryListStore.java` — HIS-03
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/JobListStore.java` — GUI-22
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/NbtViewStore.java` — GUI-16
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/SavedViewStore.java` — GS-VIEW-01, GS-VIEW-02, GS-VIEW-03, GS-VIEW-04, GS-VIEW-05, GS-VIEW-06, GS-VIEW-07, GUI-06
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/SchematicListStore.java` — SCH-05
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/ServerLimits.java` — GS-PERM-11, GS-PERM-12
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/WorldRuleStore.java` — GS-WORLD-07, GS-WORLD-10, GS-WORLD-11, GUI-12
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tool/LeftToolCatalog.java` — GS-LAYOUT-04, GS-TOOL-01
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tool/TextToolLogic.java` — GUI-10
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tutorial/EditorTutorialManager.java` — GS-FIRST-08, GS-FIRST-09, GS-FIRST-10, GS-FIRST-11, GS-FIRST-12, GS-FIRST-15, GS-FIRST-16, GS-FIRST-17, GS-FIRST-18, GS-FIRST-19, GS-FIRST-20, GS-FIRST-24, GS-PERM-03, GS-PROT-09
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui/EditorFixedColors.java` — GS-GHOST-02, GS-GHOST-04, GS-GHOST-05, GS-GHOST-06
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui/EditorGuiScale.java` — GS-NARROW-01, GS-NARROW-02, GS-NARROW-06
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui/SliceLayout.java` — GS-WORLD-02, GS-WORLD-11, GS-WORLD-12, GUI-14
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui/TimeDialCanvas.java` — GS-WORLD-01
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui/TimeDialMath.java` — GS-WORLD-01
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui/ToastNotificationManager.java` — GUI-22
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/ui/WorldSliceCanvas.java` — GS-WORLD-01, GS-WORLD-02, GS-WORLD-04, GS-WORLD-09, GS-WORLD-12, GS-WORLD-13, GS-WORLD-14, GUI-14
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/BuildPaliKeybindingManager.java` — GS-KEY-04, GS-KEYMAP-01, GS-KEYMAP-02, GS-KEYMAP-03, GS-KEYMAP-05, GS-KEYMAP-06, GS-KEYMAP-07, GS-KEYMAP-11, GS-KEYMAP-14, GS-STAGE-01, GUI-20
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/GuiText.java` — GS-FIND-03, NF-08
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/KeymapPresetManager.java` — GS-FIRST-05, GS-FIRST-13
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/cases/system/DocTreeCases.java` — CMD-TREE-01
- `gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/lang/en_us.json` — GS-NAME-02, NF-08
- `gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/lang/ko_kr.json` — GS-NAME-02, NF-08
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/BuildPaliTerrainExtension.java` — BRG-TER-01, TER-01
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/analysis/InverseNoiseEstimator.java` — TER-02
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/ErodeBrush.java` — TER-01
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/LowerBrush.java` — BRG-TER-02, TER-01
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/RaiseBrush.java` — BR-03, BRG-TER-02, TER-01
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/SmoothBrush.java` — BR-03, BRG-TER-03, TER-01
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/TerrainBrushAdapter.java` — TER-01
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/package-info.java` — TER-01
- `terrain/mod-fabric-1_21_1/src/main/java/dev/buildpali/terrain/platform/fabric/v1_21_1/TerrainCommands.java` — BRG-TER-01, BRG-TER-02, BRG-TER-03, CMD-TERRAIN-01, CMD-TERRAIN-02, TER-01, TER-02
