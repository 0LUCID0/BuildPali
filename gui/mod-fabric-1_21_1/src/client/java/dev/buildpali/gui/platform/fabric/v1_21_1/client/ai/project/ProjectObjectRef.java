package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project;

import java.util.Objects;

/**
 * 프로젝트 내에 등록된 3D 월드 오브젝트 참조 모델.
 */
public class ProjectObjectRef {

    private String id = "";
    private String name = "";
    private String type = "";
    private int blockCount = 0;
    private String dimensions = "";
    private long registeredAt = System.currentTimeMillis();

    public ProjectObjectRef() {}

    public ProjectObjectRef(String id, String name, String type, int blockCount, String dimensions) {
        this.id = id != null ? id : "";
        this.name = name != null ? name : "";
        this.type = type != null ? type : "";
        this.blockCount = blockCount;
        this.dimensions = dimensions != null ? dimensions : "";
        this.registeredAt = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id != null ? id : ""; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name != null ? name : ""; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type != null ? type : ""; }

    public int getBlockCount() { return blockCount; }
    public void setBlockCount(int blockCount) { this.blockCount = blockCount; }

    public String getDimensions() { return dimensions; }
    public void setDimensions(String dimensions) { this.dimensions = dimensions != null ? dimensions : ""; }

    public long getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(long registeredAt) { this.registeredAt = registeredAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ProjectObjectRef that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
