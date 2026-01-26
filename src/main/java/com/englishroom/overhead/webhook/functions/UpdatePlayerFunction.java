package com.englishroom.overhead.webhook.functions;

import com.englishroom.overhead.OverheadCursorPlugin;
import com.englishroom.overhead.webhook.WebhookFunction;
import com.englishroom.overhead.webhook.WebhookPayload;
import com.englishroom.overhead.webhook.WebhookResponse;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Webhook function for updating player data fields.
 * 
 * This allows parents/CRM to update player fields via inbound webhook.
 * 
 * Expected payload:
 * {
 *   "uuid": "player-uuid",
 *   "function": "update_player",
 *   "fields": {
 *     "crucial_categories_to_improve": ["category1", "category2"],
 *     "critical_anxiety_to_avoid": ["hostile mobs", "heights"],
 *     "favorite_stuff": ["pvp", "parkour"],
 *     "main_difficulties": "טקסט",
 *     "main_values_to_implement": ["אומץ", "מנהיגות"],
 *     "self_talk_main_sentence": "אני מסוגל"
 *   }
 * }
 */
public class UpdatePlayerFunction implements WebhookFunction {
    
    private final OverheadCursorPlugin plugin;
    
    public UpdatePlayerFunction(OverheadCursorPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public String getName() {
        return "update_player";
    }
    
    @Override
    public WebhookResponse execute(WebhookPayload payload) {
        UUID playerUuid = payload.getPlayerUuid();
        JsonObject json = payload.getJson();
        
        // Check if player exists in system
        String overheadName = plugin.getStoredText(playerUuid);
        if (overheadName == null) {
            return WebhookResponse.notFound("Player not found in system: " + playerUuid);
        }
        
        // Get the fields object
        if (!json.has("fields") || !json.get("fields").isJsonObject()) {
            return WebhookResponse.badRequest("Missing required 'fields' object in payload");
        }
        
        JsonObject fields = json.getAsJsonObject("fields");
        List<String> updatedFields = new ArrayList<>();
        
        // Update on main thread to ensure thread safety
        Bukkit.getScheduler().runTask(plugin, () -> {
            // Process each field
            if (fields.has("crucial_categories_to_improve")) {
                List<String> categories = parseStringList(fields.get("crucial_categories_to_improve"));
                plugin.setCrucialCategories(playerUuid, categories);
            }
            
            if (fields.has("critical_anxiety_to_avoid")) {
                List<String> anxieties = parseStringList(fields.get("critical_anxiety_to_avoid"));
                plugin.setCriticalAnxieties(playerUuid, anxieties);
            }
            
            if (fields.has("favorite_stuff")) {
                List<String> favorites = parseStringList(fields.get("favorite_stuff"));
                plugin.setFavoriteStuff(playerUuid, favorites);
            }
            
            if (fields.has("main_difficulties")) {
                String difficulties = fields.get("main_difficulties").getAsString();
                plugin.setMainDifficulties(playerUuid, difficulties);
            }
            
            if (fields.has("main_values_to_implement")) {
                List<String> values = parseStringList(fields.get("main_values_to_implement"));
                plugin.setMainValues(playerUuid, values);
            }
            
            if (fields.has("self_talk_main_sentence")) {
                String sentence = fields.get("self_talk_main_sentence").getAsString();
                plugin.setSelfTalkSentence(playerUuid, sentence);
            }
            
            // Also support updating existing fields
            if (fields.has("phone")) {
                String phone = fields.get("phone").getAsString();
                plugin.setStoredPhone(playerUuid, phone);
            }
            
            if (fields.has("email")) {
                String email = fields.get("email").getAsString();
                plugin.setStoredEmail(playerUuid, email);
            }
            
            if (fields.has("birthdate")) {
                String birthdate = fields.get("birthdate").getAsString();
                plugin.setStoredBirthdate(playerUuid, birthdate);
            }
            
            if (fields.has("client_status")) {
                String status = fields.get("client_status").getAsString();
                plugin.setClientStatus(playerUuid, status);
            }
            
            if (fields.has("notes")) {
                String notes = fields.get("notes").getAsString();
                plugin.setStoredNotes(playerUuid, notes);
            }
        });
        
        // Track which fields were updated
        for (String key : fields.keySet()) {
            updatedFields.add(key);
        }
        
        // Build response
        JsonObject data = new JsonObject();
        data.addProperty("uuid", playerUuid.toString());
        data.addProperty("function", getName());
        data.addProperty("updated_fields", String.join(", ", updatedFields));
        data.addProperty("fields_count", updatedFields.size());
        
        return WebhookResponse.success("Updated " + updatedFields.size() + " field(s) for player", data);
    }
    
    /**
     * Parse a JSON element as a list of strings.
     * Supports both JSON arrays and comma-separated strings.
     */
    private List<String> parseStringList(JsonElement element) {
        List<String> result = new ArrayList<>();
        
        if (element == null || element.isJsonNull()) {
            return result;
        }
        
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement item : array) {
                if (!item.isJsonNull()) {
                    result.add(item.getAsString().trim());
                }
            }
        } else {
            // Treat as comma-separated string
            String str = element.getAsString();
            for (String part : str.split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    result.add(trimmed);
                }
            }
        }
        
        return result;
    }
}

