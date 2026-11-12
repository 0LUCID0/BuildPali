package dev.buildpali.ai.logic.agent;

/**
 * 7대 객체 표현 계층 (7 Hierarchical Layers of Object Representation).
 * <p>
 * 하나의 복셀 건축물/오브젝트를 가장 거시적인 메타 정체성부터
 * 가장 미시적인 원자 블록 상태까지 수학적·의미론적으로 표현하는 계층 구조입니다.
 */
public enum ObjectRepresentationLayer {

    /**
     * Layer 7: 메타 의미론 & 절차적 생성 레시피.
     * 객체의 건축 양식(고딕, 오리엔탈 등), 테마, 역사성, 절차적 확장 규칙을 규정.
     */
    L7_META_SEMANTIC(7, "Meta-Semantic & Recipe", "객체 양식, 정체성 및 절차적 생성 레시피"),

    /**
     * Layer 6: 공간 구획 & 룸 인접 토폴로지.
     * 방, 복도, 계단실 보이드, 기능별 공간 연결망(Adjacency Graph).
     */
    L6_SPATIAL_TOPOLOGY(6, "Spatial Topology", "공간 기능 구획 및 동선 인접 그래프"),

    /**
     * Layer 5: 객체 엔티티 & 트랜스폼.
     * 기준점(Pivot), AABB 바운딩 박스, 회전/스케일 변환 및 매싱 볼륨.
     */
    L5_OBJECT_ENTITY(5, "Object Entity & Transform", "피벗 앵커, 바운딩 박스 및 거시 매싱"),

    /**
     * Layer 4: 구조 부품 & 서브어셈블리.
     * 트러스, 기둥 세트(주두+주신+주초), 창호 유닛, 난간 등 복합 기능 부품.
     */
    L4_COMPONENT_ASSEMBLY(4, "Component Assembly", "트러스, 기둥 오더, 창호 등 모듈러 부품"),

    /**
     * Layer 3: 매개변수 기하 곡면.
     * 현수선 아치, 일엽쌍곡면 타워, 돔 셸, 비상하는 처마 곡선, 나선 계단 등 수학적 3D 곡면.
     */
    L3_PARAMETRIC_GEOMETRY(3, "Parametric Geometry", "수학적 3D 연속 곡면 및 기하학적 형태"),

    /**
     * Layer 2: 재질 팔레트 & 텍스처 스킨.
     * 수직/방사형 그라데이션, 명도 대비, 풍화 디더링, 색온도 조화.
     */
    L2_MATERIAL_PALETTE(2, "Material Palette & Skin", "블록 팔레트 그라데이션, 질감 및 풍화"),

    /**
     * Layer 1: 원자적 복셀 & 블록 상태.
     * 최종 (x, y, z) 좌표, 블록 ID, BlockState 속성, 중력 하중 안전성 및 레드스톤 로직.
     */
    L1_ATOMIC_VOXEL(1, "Atomic Voxel & State", "원자 블록 좌표, BlockState, 하중 역학 및 회로");

    private final int level;
    private final String standardName;
    private final String description;

    ObjectRepresentationLayer(int level, String standardName, String description) {
        this.level = level;
        this.standardName = standardName;
        this.description = description;
    }

    public int getLevel() {
        return level;
    }

    public String getStandardName() {
        return standardName;
    }

    public String getDescription() {
        return description;
    }
}
