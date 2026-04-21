package io.r2h.engine.api.model;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ConnectedAppInfo implements Parcelable {
    private final String displayName;
    private final String packageName;
    private final boolean available;
    private final boolean trusted;
    private final boolean engineBindingDeclared;
    private final String connectionStatus;
    private final Long lastSeenEpochMs;
    private final ArrayList<String> supportedCapabilities;
    private final String sessionState;

    public ConnectedAppInfo(
            String displayName,
            String packageName,
            boolean available,
            boolean trusted,
            boolean engineBindingDeclared,
            String connectionStatus,
            Long lastSeenEpochMs,
            List<String> supportedCapabilities,
            String sessionState
    ) {
        this.displayName = Objects.requireNonNull(displayName);
        this.packageName = Objects.requireNonNull(packageName);
        this.available = available;
        this.trusted = trusted;
        this.engineBindingDeclared = engineBindingDeclared;
        this.connectionStatus = Objects.requireNonNull(connectionStatus);
        this.lastSeenEpochMs = lastSeenEpochMs;
        this.supportedCapabilities = new ArrayList<>(supportedCapabilities == null ? List.of() : supportedCapabilities);
        this.sessionState = sessionState;
    }

    private ConnectedAppInfo(Parcel in) {
        this.displayName = Objects.requireNonNull(in.readString());
        this.packageName = Objects.requireNonNull(in.readString());
        this.available = in.readByte() != 0;
        this.trusted = in.readByte() != 0;
        this.engineBindingDeclared = in.readByte() != 0;
        this.connectionStatus = Objects.requireNonNull(in.readString());
        this.lastSeenEpochMs = in.readByte() == 0 ? null : in.readLong();
        this.supportedCapabilities = new ArrayList<>();
        in.readStringList(this.supportedCapabilities);
        this.sessionState = in.readString();
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPackageName() {
        return packageName;
    }

    public boolean isAvailable() {
        return available;
    }

    public boolean isTrusted() {
        return trusted;
    }

    public boolean isEngineBindingDeclared() {
        return engineBindingDeclared;
    }

    public String getConnectionStatus() {
        return connectionStatus;
    }

    public Long getLastSeenEpochMs() {
        return lastSeenEpochMs;
    }

    public List<String> getSupportedCapabilities() {
        return List.copyOf(supportedCapabilities);
    }

    public String getSessionState() {
        return sessionState;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(displayName);
        dest.writeString(packageName);
        dest.writeByte((byte) (available ? 1 : 0));
        dest.writeByte((byte) (trusted ? 1 : 0));
        dest.writeByte((byte) (engineBindingDeclared ? 1 : 0));
        dest.writeString(connectionStatus);
        if (lastSeenEpochMs == null) {
            dest.writeByte((byte) 0);
        } else {
            dest.writeByte((byte) 1);
            dest.writeLong(lastSeenEpochMs);
        }
        dest.writeStringList(supportedCapabilities);
        dest.writeString(sessionState);
    }

    public static final Creator<ConnectedAppInfo> CREATOR = new Creator<>() {
        @Override
        public ConnectedAppInfo createFromParcel(Parcel source) {
            return new ConnectedAppInfo(source);
        }

        @Override
        public ConnectedAppInfo[] newArray(int size) {
            return new ConnectedAppInfo[size];
        }
    };

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ConnectedAppInfo that)) return false;
        return available == that.available
                && trusted == that.trusted
                && engineBindingDeclared == that.engineBindingDeclared
                && Objects.equals(displayName, that.displayName)
                && Objects.equals(packageName, that.packageName)
                && Objects.equals(connectionStatus, that.connectionStatus)
                && Objects.equals(lastSeenEpochMs, that.lastSeenEpochMs)
                && Objects.equals(supportedCapabilities, that.supportedCapabilities)
                && Objects.equals(sessionState, that.sessionState);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                displayName,
                packageName,
                available,
                trusted,
                engineBindingDeclared,
                connectionStatus,
                lastSeenEpochMs,
                supportedCapabilities,
                sessionState
        );
    }

    @Override
    public String toString() {
        return "ConnectedAppInfo{"
                + "displayName='" + displayName + '\''
                + ", packageName='" + packageName + '\''
                + ", available=" + available
                + ", trusted=" + trusted
                + ", engineBindingDeclared=" + engineBindingDeclared
                + ", connectionStatus='" + connectionStatus + '\''
                + ", lastSeenEpochMs=" + lastSeenEpochMs
                + ", supportedCapabilities=" + supportedCapabilities
                + ", sessionState='" + sessionState + '\''
                + '}';
    }
}

