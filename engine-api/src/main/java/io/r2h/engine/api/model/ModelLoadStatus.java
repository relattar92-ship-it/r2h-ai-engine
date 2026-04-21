package io.r2h.engine.api.model;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

public final class ModelLoadStatus implements Parcelable {
    private final String modelId;
    private final String modelName;
    private final String modelType;
    private final String backendId;
    private final String backendLabel;
    private final String state;
    private final Integer progressPercent;
    private final String phase;
    private final String executionTarget;
    private final String errorMessage;
    private final Long loadDurationMs;
    private final Long fileSizeBytes;
    private final Long lastSuccessfulLoadEpochMs;

    public ModelLoadStatus(
            String modelId,
            String modelName,
            String modelType,
            String backendId,
            String backendLabel,
            String state,
            Integer progressPercent,
            String phase,
            String executionTarget,
            String errorMessage,
            Long loadDurationMs,
            Long fileSizeBytes,
            Long lastSuccessfulLoadEpochMs
    ) {
        this.modelId = modelId;
        this.modelName = modelName;
        this.modelType = modelType;
        this.backendId = backendId;
        this.backendLabel = backendLabel;
        this.state = Objects.requireNonNull(state);
        this.progressPercent = progressPercent;
        this.phase = phase;
        this.executionTarget = executionTarget;
        this.errorMessage = errorMessage;
        this.loadDurationMs = loadDurationMs;
        this.fileSizeBytes = fileSizeBytes;
        this.lastSuccessfulLoadEpochMs = lastSuccessfulLoadEpochMs;
    }

    private ModelLoadStatus(Parcel in) {
        this.modelId = in.readString();
        this.modelName = in.readString();
        this.modelType = in.readString();
        this.backendId = in.readString();
        this.backendLabel = in.readString();
        this.state = Objects.requireNonNull(in.readString());
        this.progressPercent = readNullableInt(in);
        this.phase = in.readString();
        this.executionTarget = in.readString();
        this.errorMessage = in.readString();
        this.loadDurationMs = readNullableLong(in);
        this.fileSizeBytes = readNullableLong(in);
        this.lastSuccessfulLoadEpochMs = readNullableLong(in);
    }

    public String getModelId() {
        return modelId;
    }

    public String getModelName() {
        return modelName;
    }

    public String getModelType() {
        return modelType;
    }

    public String getBackendId() {
        return backendId;
    }

    public String getBackendLabel() {
        return backendLabel;
    }

    public String getState() {
        return state;
    }

    public Integer getProgressPercent() {
        return progressPercent;
    }

    public String getPhase() {
        return phase;
    }

    public String getExecutionTarget() {
        return executionTarget;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Long getLoadDurationMs() {
        return loadDurationMs;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public Long getLastSuccessfulLoadEpochMs() {
        return lastSuccessfulLoadEpochMs;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(modelId);
        dest.writeString(modelName);
        dest.writeString(modelType);
        dest.writeString(backendId);
        dest.writeString(backendLabel);
        dest.writeString(state);
        writeNullableInt(dest, progressPercent);
        dest.writeString(phase);
        dest.writeString(executionTarget);
        dest.writeString(errorMessage);
        writeNullableLong(dest, loadDurationMs);
        writeNullableLong(dest, fileSizeBytes);
        writeNullableLong(dest, lastSuccessfulLoadEpochMs);
    }

    public static final Creator<ModelLoadStatus> CREATOR = new Creator<>() {
        @Override
        public ModelLoadStatus createFromParcel(Parcel source) {
            return new ModelLoadStatus(source);
        }

        @Override
        public ModelLoadStatus[] newArray(int size) {
            return new ModelLoadStatus[size];
        }
    };

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ModelLoadStatus that)) return false;
        return Objects.equals(modelId, that.modelId)
                && Objects.equals(modelName, that.modelName)
                && Objects.equals(modelType, that.modelType)
                && Objects.equals(backendId, that.backendId)
                && Objects.equals(backendLabel, that.backendLabel)
                && Objects.equals(state, that.state)
                && Objects.equals(progressPercent, that.progressPercent)
                && Objects.equals(phase, that.phase)
                && Objects.equals(executionTarget, that.executionTarget)
                && Objects.equals(errorMessage, that.errorMessage)
                && Objects.equals(loadDurationMs, that.loadDurationMs)
                && Objects.equals(fileSizeBytes, that.fileSizeBytes)
                && Objects.equals(lastSuccessfulLoadEpochMs, that.lastSuccessfulLoadEpochMs);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                modelId,
                modelName,
                modelType,
                backendId,
                backendLabel,
                state,
                progressPercent,
                phase,
                executionTarget,
                errorMessage,
                loadDurationMs,
                fileSizeBytes,
                lastSuccessfulLoadEpochMs
        );
    }

    @Override
    public String toString() {
        return "ModelLoadStatus{"
                + "modelId='" + modelId + '\''
                + ", modelName='" + modelName + '\''
                + ", modelType='" + modelType + '\''
                + ", backendId='" + backendId + '\''
                + ", backendLabel='" + backendLabel + '\''
                + ", state='" + state + '\''
                + ", progressPercent=" + progressPercent
                + ", phase='" + phase + '\''
                + ", executionTarget='" + executionTarget + '\''
                + ", errorMessage='" + errorMessage + '\''
                + ", loadDurationMs=" + loadDurationMs
                + ", fileSizeBytes=" + fileSizeBytes
                + ", lastSuccessfulLoadEpochMs=" + lastSuccessfulLoadEpochMs
                + '}';
    }

    private static void writeNullableLong(Parcel dest, Long value) {
        if (value == null) {
            dest.writeByte((byte) 0);
        } else {
            dest.writeByte((byte) 1);
            dest.writeLong(value);
        }
    }

    private static Long readNullableLong(Parcel in) {
        return in.readByte() == 0 ? null : in.readLong();
    }

    private static void writeNullableInt(Parcel dest, Integer value) {
        if (value == null) {
            dest.writeByte((byte) 0);
        } else {
            dest.writeByte((byte) 1);
            dest.writeInt(value);
        }
    }

    private static Integer readNullableInt(Parcel in) {
        return in.readByte() == 0 ? null : in.readInt();
    }
}

