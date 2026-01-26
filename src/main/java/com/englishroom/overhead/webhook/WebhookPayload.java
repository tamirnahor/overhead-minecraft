package com.englishroom.overhead.webhook;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents an incoming webhook payload.
 */
public class WebhookPayload {
    
    private final String rawJson;
    private final JsonObject json;
    
    // Common fields
    private UUID playerUuid;
    private String function;
    private long timestamp;
    
    // Quest-specific fields
    private String questId;
    private String questLabel; // Display label (replaces questId in GUI)
    private String questDescription; // Description shown in reward item lore
    private String questItem; // Custom item material for the reward icon (e.g., "Oxidized_Copper")
    private String rewardStyle;
    private List<RewardItem> rewardItems;
    private String message;
    private List<String> rewardLocations; // Worlds where reward can be claimed
    
    // General fields
    private int amount;
    private String reason;
    private boolean notify;
    private String field;
    private String value;
    private String type;
    
    public WebhookPayload(String rawJson) throws IllegalArgumentException {
        this.rawJson = rawJson;
        
        try {
            this.json = JsonParser.parseString(rawJson).getAsJsonObject();
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid JSON payload: " + e.getMessage());
        }
        
        parse();
    }
    
    private void parse() throws IllegalArgumentException {
        // Required: uuid
        if (!json.has("uuid") || json.get("uuid").isJsonNull()) {
            throw new IllegalArgumentException("Missing required field: uuid");
        }
        
        String uuidStr = json.get("uuid").getAsString();
        try {
            this.playerUuid = UUID.fromString(uuidStr);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid UUID format: " + uuidStr);
        }
        
        // Required: function
        if (!json.has("function") || json.get("function").isJsonNull()) {
            throw new IllegalArgumentException("Missing required field: function");
        }
        this.function = json.get("function").getAsString();
        
        // Optional: timestamp
        this.timestamp = json.has("timestamp") ? json.get("timestamp").getAsLong() : System.currentTimeMillis();
        
        // Quest-specific fields
        this.questId = getStringOrNull("quest_id");
        this.questLabel = getStringOrNull("quest_label");
        this.questDescription = getStringOrNull("quest_description");
        this.questItem = getStringOrNull("quest_item");
        this.rewardStyle = getStringOrNull("reward_style");
        this.message = getStringOrNull("message");
        
        // Parse reward_locations - can be comma-separated string or JSON array
        if (json.has("reward_locations") && !json.get("reward_locations").isJsonNull()) {
            this.rewardLocations = new ArrayList<>();
            if (json.get("reward_locations").isJsonArray()) {
                JsonArray locArray = json.getAsJsonArray("reward_locations");
                for (JsonElement elem : locArray) {
                    if (!elem.isJsonNull()) {
                        rewardLocations.add(elem.getAsString().trim().toLowerCase());
                    }
                }
            } else {
                // Comma-separated string
                String locString = json.get("reward_locations").getAsString();
                for (String loc : locString.split(",")) {
                    rewardLocations.add(loc.trim().toLowerCase());
                }
            }
        }
        
        // Parse reward_items array
        if (json.has("reward_items") && json.get("reward_items").isJsonArray()) {
            this.rewardItems = new ArrayList<>();
            JsonArray itemsArray = json.getAsJsonArray("reward_items");
            for (JsonElement element : itemsArray) {
                if (element.isJsonObject()) {
                    JsonObject itemObj = element.getAsJsonObject();
                    String item = itemObj.has("item") ? itemObj.get("item").getAsString() : null;
                    int itemAmount = itemObj.has("amount") ? itemObj.get("amount").getAsInt() : 1;
                    String itemLabel = itemObj.has("label") ? itemObj.get("label").getAsString() : null;
                    if (item != null) {
                        rewardItems.add(new RewardItem(item, itemAmount, itemLabel));
                    }
                }
            }
        }
        
        // General fields
        this.amount = json.has("amount") ? json.get("amount").getAsInt() : 0;
        this.reason = getStringOrNull("reason");
        this.notify = json.has("notify") ? json.get("notify").getAsBoolean() : true;
        this.field = getStringOrNull("field");
        this.value = getStringOrNull("value");
        this.type = getStringOrNull("type");
    }
    
    private String getStringOrNull(String key) {
        if (json.has(key) && !json.get(key).isJsonNull()) {
            return json.get(key).getAsString();
        }
        return null;
    }
    
    // Getters
    
    public String getRawJson() {
        return rawJson;
    }
    
    public JsonObject getJson() {
        return json;
    }
    
    public UUID getPlayerUuid() {
        return playerUuid;
    }
    
    public String getFunction() {
        return function;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public String getQuestId() {
        return questId;
    }
    
    public String getQuestLabel() {
        return questLabel;
    }
    
    public String getQuestDescription() {
        return questDescription;
    }
    
    public String getQuestItem() {
        return questItem;
    }
    
    public String getRewardStyle() {
        return rewardStyle;
    }
    
    public List<RewardItem> getRewardItems() {
        return rewardItems;
    }
    
    public String getMessage() {
        return message;
    }
    
    public List<String> getRewardLocations() {
        return rewardLocations;
    }
    
    public int getAmount() {
        return amount;
    }
    
    public String getReason() {
        return reason;
    }
    
    public boolean isNotify() {
        return notify;
    }
    
    public String getField() {
        return field;
    }
    
    public String getValue() {
        return value;
    }
    
    public String getType() {
        return type;
    }
    
    /**
     * Represents a single reward item.
     */
    public static class RewardItem {
        private final String item;
        private final int amount;
        private final String label; // Display label for the item
        
        public RewardItem(String item, int amount) {
            this(item, amount, null);
        }
        
        public RewardItem(String item, int amount, String label) {
            this.item = item;
            this.amount = amount;
            this.label = label;
        }
        
        public String getItem() {
            return item;
        }
        
        public int getAmount() {
            return amount;
        }
        
        public String getLabel() {
            return label;
        }
        
        /**
         * Get display name - uses label if available, otherwise item name.
         */
        public String getDisplayName() {
            if (label != null && !label.isEmpty()) {
                return label;
            }
            // Format item name: Replace underscores with spaces
            return item.replace("_", " ");
        }
        
        public boolean isCC() {
            return "CC".equalsIgnoreCase(item);
        }
        
        public boolean isCustom() {
            return item != null && item.toLowerCase().startsWith("custom:");
        }
        
        public String getCustomItemId() {
            if (isCustom()) {
                return item.substring("custom:".length());
            }
            return null;
        }
        
        @Override
        public String toString() {
            return getDisplayName() + " x" + amount;
        }
    }
}

