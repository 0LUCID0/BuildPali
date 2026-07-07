package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;

/**
 * NBT / 아이템 속성 에디터 — owo-lib 기반.
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>현재 들고 있는 아이템 정보 표시</li>
 *   <li>커스텀 이름 변경</li>
 *   <li>인챈트 목록 표시</li>
 *   <li>내구도 / 개수 정보</li>
 *   <li>NBT 원본 텍스트 표시 (읽기 전용)</li>
 * </ul>
 */
public class OwoNbtEditorScreen extends BaseOwoEditorPanel {

    private String customName = "";

    public OwoNbtEditorScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.nbt_editor"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) {
            content.child(infoLabel("§c플레이어를 찾을 수 없음"));
            return;
        }

        ItemStack held = client.player.getMainHandStack();
        if (held.isEmpty()) {
            content.child(sectionHeader("▶ 아이템 없음"));
            content.child(infoLabel("§8아이템을 들고 이 패널을 열어주세요"));
            return;
        }

        // ── 기본 정보 ─────────────────────────────────────
        content.child(sectionHeader("▶ 아이템 정보"));
        content.child(infoRow("아이템:", held.getName().getString()));
        content.child(infoRow("ID:", net.minecraft.registry.Registries.ITEM.getId(held.getItem()).toString()));
        content.child(infoRow("개수:", String.valueOf(held.getCount())));

        if (held.isDamageable()) {
            int dur = held.getMaxDamage() - held.getDamage();
            content.child(infoRow("내구도:", dur + " / " + held.getMaxDamage()));
        }

        // ── 인챈트 ────────────────────────────────────────
        if (!held.getEnchantments().isEmpty()) {
            content.child(sectionHeader("▶ 인챈트"));
            held.getEnchantments().getEnchantments().forEach(entry -> {
                String enchName = entry.getKey().map(k -> k.getValue().toString())
                        .orElse("?");
                int level = held.getEnchantments().getLevel(entry);
                content.child(infoRow("", "§b" + enchName + " §8Lv." + level));
            });
        }

        // ── 커스텀 이름 변경 ──────────────────────────────
        content.child(sectionHeader("▶ 커스텀 이름"));
        // 커스텀 이름 여부 (1.21.1: DataComponentTypes.CUSTOM_NAME 사용)
        String currentName = held.getName().getString();
        if (customName.isEmpty()) customName = currentName;

        FlowLayout nameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        nameRow.gap(4).padding(Insets.of(0, 0, 4, 0));
        TextBoxComponent nameBox = Components.textBox(Sizing.fill(), customName);
        nameBox.onChanged().subscribe(v -> customName = v);
        nameRow.child(w(nameBox));
        nameRow.child(ws(
            Components.button(Text.translatable("gui.button.apply"), b -> {
                if (!customName.isBlank()) {
                    sendRename(customName);
                }
            }), Sizing.fixed(40), Sizing.fixed(18)
        ));
        content.child(nameRow);
        content.child(infoLabel("§8/bp tool rename <이름> 명령을 사용합니다"));

        // ── NBT 원본 ──────────────────────────────────────
        content.child(sectionHeader("▶ NBT (읽기 전용)"));
        String nbt = held.getComponents().toString();
        // 최대 200자
        String nbtDisplay = nbt.length() > 200 ? nbt.substring(0, 197) + "..." : nbt;
        content.child(infoLabel("§8" + nbtDisplay));

        // ── 액션 ─────────────────────────────────────────
        content.child(sectionHeader("▶ 빠른 액션"));
        content.child(halfBtnRow(
                "🗑 커스텀 이름 제거", b -> sendRename(""),
                "📋 ID 복사",         b -> copyToClipboard(
                        net.minecraft.registry.Registries.ITEM.getId(held.getItem()).toString())
        ));
    }

    private FlowLayout infoRow(String label, String value) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(14));
        row.gap(4).padding(Insets.of(0, 0, 2, 0));
        if (!label.isEmpty()) {
            row.child(Components.label(Text.literal("§8" + label))
                    .sizing(Sizing.fixed(50), Sizing.content()));
        }
        row.child(Components.label(Text.literal("§7" + value))
                .sizing(Sizing.fill(100), Sizing.content()));
        return row;
    }

    private void sendRename(String name) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null
                || client.player.networkHandler == null) return;
        String cmd = name.isBlank() ? "bp tool clearname" : "bp tool rename " + name;
        client.player.networkHandler.sendChatCommand(cmd);
        EditorState.get()
                .showToast(name.isBlank() ? "§f커스텀 이름 제거됨" : "§f이름 변경: §b" + name, false);
    }

    private void copyToClipboard(String text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            client.keyboard.setClipboard(text);
            EditorState.get()
                    .showToast("§f클립보드에 복사됨: §7" + text, false);
        }
    }
}




