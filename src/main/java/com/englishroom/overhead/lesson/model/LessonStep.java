package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;

public final class LessonStep {
    @SerializedName(value="Step_id")
    private int stepId;
    @SerializedName(value="Step_name")
    private String stepName;
    @SerializedName(value="step_Display_text")
    private String displayText;
    @SerializedName(value="Step_type")
    private String stepType;
    @SerializedName(value="Step_action")
    private String stepAction;
    @SerializedName(value="Step_timer")
    private String stepTimer;

    public int getStepId() {
        return this.stepId;
    }

    public String getStepName() {
        return this.stepName != null ? this.stepName.replace("\\n", "\n") : null;
    }

    public String getDisplayText() {
        return this.displayText != null ? this.displayText.replace("\\n", "\n") : null;
    }

    public String getStepType() {
        return this.stepType != null ? this.stepType.replace("\\n", "\n") : null;
    }

    public String getStepAction() {
        return this.stepAction != null ? this.stepAction.replace("\\n", "\n") : null;
    }

    public String getStepTimer() {
        return this.stepTimer;
    }
}

