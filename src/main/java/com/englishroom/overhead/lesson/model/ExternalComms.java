package com.englishroom.overhead.lesson.model;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;

public final class ExternalComms {
    @SerializedName(value="batches")
    private List<Batch> batches;

    public List<Batch> getBatches() {
        return this.batches == null ? Collections.emptyList() : Collections.unmodifiableList(this.batches);
    }
}

