package dev.buildpali.ai.logic.synthesis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Optional-mod bridge for synthesis: tracks which economy/quest mods exist and emits their commands, or logs a skip.
 *
 * <p>Ships default economy and quest bridges; callers can swap them in.
 */
public final class BridgeLayer {
    
    public interface EconomyModBridge {
        List<String> registerShop(String shopId, String npcId, Map<String, Double> prices);
        List<String> setTaxRate(String shopId, double rate);
        boolean isAvailable();
    }
    
    public interface QuestModBridge {
        List<String> registerQuest(String questId, String startNpcId, String triggerCoordinate, String rewardItem, int rewardAmount);
        boolean isAvailable();
    }
    
    private final Map<String, Boolean> modAvailability = new HashMap<>();
    private final List<String> systemLogs = new ArrayList<>();
    private EconomyModBridge economyBridge;
    private QuestModBridge questBridge;
    
    public BridgeLayer() {
        modAvailability.put("custom_economy", true);
        modAvailability.put("npc_quest", true);
        
        this.economyBridge = new DefaultEconomyBridge(this);
        this.questBridge = new DefaultQuestBridge(this);
    }
    
    public void setModAvailable(String modId, boolean available) {
        modAvailability.put(modId, available);
    }
    
    public boolean isModAvailable(String modId) {
        Boolean avail = modAvailability.get(modId);
        return avail != null && avail;
    }
    
    public List<String> getSystemLogs() { return systemLogs; }
    
    public EconomyModBridge getEconomyBridge() { return economyBridge; }
    public void setEconomyBridge(EconomyModBridge bridge) { this.economyBridge = bridge; }
    
    public QuestModBridge getQuestBridge() { return questBridge; }
    public void setQuestBridge(QuestModBridge bridge) { this.questBridge = bridge; }
    
    private static class DefaultEconomyBridge implements EconomyModBridge {
        private final BridgeLayer layer;
        DefaultEconomyBridge(BridgeLayer layer) { this.layer = layer; }
        
        @Override
        public List<String> registerShop(String shopId, String npcId, Map<String, Double> prices) {
            List<String> cmds = new ArrayList<String>();
            if (!isAvailable()) {
                layer.getSystemLogs().add("[EconomyBridge] Isolated: custom_economy mod is unavailable. Skipping command registration.");
                return cmds;
            }
            StringBuilder sb = new StringBuilder("/economy register_shop ").append(shopId).append(" npc=").append(npcId).append(" prices=");
            boolean first = true;
            for (Map.Entry<String, Double> entry : prices.entrySet()) {
                if (!first) sb.append(",");
                sb.append(entry.getKey()).append(":").append(entry.getValue());
                first = false;
            }
            cmds.add(sb.toString());
            return cmds;
        }
        
        @Override
        public List<String> setTaxRate(String shopId, double rate) {
            List<String> cmds = new ArrayList<String>();
            if (!isAvailable()) return cmds;
            cmds.add("/economy tax_rate " + shopId + " " + rate);
            return cmds;
        }
        
        @Override
        public boolean isAvailable() { return layer.isModAvailable("custom_economy"); }
    }
    
    private static class DefaultQuestBridge implements QuestModBridge {
        private final BridgeLayer layer;
        DefaultQuestBridge(BridgeLayer layer) { this.layer = layer; }
        
        @Override
        public List<String> registerQuest(String questId, String startNpcId, String triggerCoordinate, String rewardItem, int rewardAmount) {
            List<String> cmds = new ArrayList<String>();
            if (!isAvailable()) {
                layer.getSystemLogs().add("[QuestBridge] Isolated: npc_quest mod is unavailable. Skipping command registration.");
                return cmds;
            }
            cmds.add("/quest register " + questId + " npc=" + startNpcId + " trigger=" + triggerCoordinate + " reward=" + rewardItem + ":" + rewardAmount);
            return cmds;
        }
        
        @Override
        public boolean isAvailable() { return layer.isModAvailable("npc_quest"); }
    }
}
