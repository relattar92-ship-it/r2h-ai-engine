/*
 * This file is auto-generated.  DO NOT MODIFY.
 * Using: C:\Users\relat\AppData\Local\Android\Sdk\build-tools\35.0.0\aidl.exe -pC:\Users\relat\AppData\Local\Android\Sdk\platforms\android-36\framework.aidl -oE:\Projects\r2h-ai-engine\engine-api\build\generated\aidl_source_output_dir\debug\out -IE:\Projects\r2h-ai-engine\engine-api\src\main\aidl -IE:\Projects\r2h-ai-engine\engine-api\src\debug\aidl -dC:\Users\relat\AppData\Local\Temp\aidl3132606955997485504.d E:\Projects\r2h-ai-engine\engine-api\src\main\aidl\io\r2h\engine\api\IR2hEngineService.aidl
 */
package io.r2h.engine.api;
public interface IR2hEngineService extends android.os.IInterface
{
  /** Default implementation for IR2hEngineService. */
  public static class Default implements io.r2h.engine.api.IR2hEngineService
  {
    // Returns API_VERSION as declared above. Safe to call immediately after binding.
    @Override public int getApiVersion() throws android.os.RemoteException
    {
      return 0;
    }
    // Returns a snapshot of the engine's current operational state.
    // Never blocks. Returns UNAVAILABLE state if the engine is mid-initialization.
    @Override public io.r2h.engine.api.model.EngineStatus getEngineStatus() throws android.os.RemoteException
    {
      return null;
    }
    // Returns the list of GGUF model files currently known to the model-manager.
    // An empty list is returned (not null) if no models are installed.
    @Override public java.util.List<io.r2h.engine.api.model.ModelInfo> listInstalledModels() throws android.os.RemoteException
    {
      return null;
    }
    // Submits a generation request. The engine queues it and begins processing
    // asynchronously. Progress and results are delivered via callback.
    //
    // Preconditions:
    //   - request.modelId must match a loaded model (isLoaded == true in ModelInfo).
    //   - request.requestId must be unique per client session. Duplicate IDs are
    //     rejected with EngineError(INTERNAL_ERROR).
    //   - Queue capacity is 10. Requests beyond capacity are rejected immediately
    //     with EngineError(QUEUE_FULL); callback.onError is called before return.
    //
    // The callback binder is held weakly. If the client process dies, the engine
    // detects the dead binder and cancels the associated request internally.
    @Override public void generate(io.r2h.engine.api.model.GenerateRequest request, io.r2h.engine.api.IR2hGenerateCallback callback) throws android.os.RemoteException
    {
    }
    // Requests cancellation of an in-progress or queued generation.
    // If the request is found, the engine will deliver callback.onComplete with
    // finishReason == CANCELLED as the terminal event. No-op if requestId is unknown.
    @Override public void cancel(java.lang.String requestId) throws android.os.RemoteException
    {
    }
    // Instructs the engine to load the specified model into memory if not already
    // loaded, so that the first generate() call on that model is faster.
    // Fire-and-forget. No callback. Errors during warmup are silently absorbed;
    // they will surface as typed errors on the first generate() call.
    @Override public void warmup(java.lang.String modelId) throws android.os.RemoteException
    {
    }
    @Override
    public android.os.IBinder asBinder() {
      return null;
    }
  }
  /** Local-side IPC implementation stub class. */
  public static abstract class Stub extends android.os.Binder implements io.r2h.engine.api.IR2hEngineService
  {
    /** Construct the stub at attach it to the interface. */
    @SuppressWarnings("this-escape")
    public Stub()
    {
      this.attachInterface(this, DESCRIPTOR);
    }
    /**
     * Cast an IBinder object into an io.r2h.engine.api.IR2hEngineService interface,
     * generating a proxy if needed.
     */
    public static io.r2h.engine.api.IR2hEngineService asInterface(android.os.IBinder obj)
    {
      if ((obj==null)) {
        return null;
      }
      android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
      if (((iin!=null)&&(iin instanceof io.r2h.engine.api.IR2hEngineService))) {
        return ((io.r2h.engine.api.IR2hEngineService)iin);
      }
      return new io.r2h.engine.api.IR2hEngineService.Stub.Proxy(obj);
    }
    @Override public android.os.IBinder asBinder()
    {
      return this;
    }
    @Override public boolean onTransact(int code, android.os.Parcel data, android.os.Parcel reply, int flags) throws android.os.RemoteException
    {
      java.lang.String descriptor = DESCRIPTOR;
      if (code >= android.os.IBinder.FIRST_CALL_TRANSACTION && code <= android.os.IBinder.LAST_CALL_TRANSACTION) {
        data.enforceInterface(descriptor);
      }
      if (code == INTERFACE_TRANSACTION) {
        reply.writeString(descriptor);
        return true;
      }
      switch (code)
      {
        case TRANSACTION_getApiVersion:
        {
          int _result = this.getApiVersion();
          reply.writeNoException();
          reply.writeInt(_result);
          break;
        }
        case TRANSACTION_getEngineStatus:
        {
          io.r2h.engine.api.model.EngineStatus _result = this.getEngineStatus();
          reply.writeNoException();
          _Parcel.writeTypedObject(reply, _result, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE);
          break;
        }
        case TRANSACTION_listInstalledModels:
        {
          java.util.List<io.r2h.engine.api.model.ModelInfo> _result = this.listInstalledModels();
          reply.writeNoException();
          _Parcel.writeTypedList(reply, _result, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE);
          break;
        }
        case TRANSACTION_generate:
        {
          io.r2h.engine.api.model.GenerateRequest _arg0;
          _arg0 = _Parcel.readTypedObject(data, io.r2h.engine.api.model.GenerateRequest.CREATOR);
          io.r2h.engine.api.IR2hGenerateCallback _arg1;
          _arg1 = io.r2h.engine.api.IR2hGenerateCallback.Stub.asInterface(data.readStrongBinder());
          this.generate(_arg0, _arg1);
          break;
        }
        case TRANSACTION_cancel:
        {
          java.lang.String _arg0;
          _arg0 = data.readString();
          this.cancel(_arg0);
          break;
        }
        case TRANSACTION_warmup:
        {
          java.lang.String _arg0;
          _arg0 = data.readString();
          this.warmup(_arg0);
          break;
        }
        default:
        {
          return super.onTransact(code, data, reply, flags);
        }
      }
      return true;
    }
    private static class Proxy implements io.r2h.engine.api.IR2hEngineService
    {
      private android.os.IBinder mRemote;
      Proxy(android.os.IBinder remote)
      {
        mRemote = remote;
      }
      @Override public android.os.IBinder asBinder()
      {
        return mRemote;
      }
      public java.lang.String getInterfaceDescriptor()
      {
        return DESCRIPTOR;
      }
      // Returns API_VERSION as declared above. Safe to call immediately after binding.
      @Override public int getApiVersion() throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        android.os.Parcel _reply = android.os.Parcel.obtain();
        int _result;
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          boolean _status = mRemote.transact(Stub.TRANSACTION_getApiVersion, _data, _reply, 0);
          _reply.readException();
          _result = _reply.readInt();
        }
        finally {
          _reply.recycle();
          _data.recycle();
        }
        return _result;
      }
      // Returns a snapshot of the engine's current operational state.
      // Never blocks. Returns UNAVAILABLE state if the engine is mid-initialization.
      @Override public io.r2h.engine.api.model.EngineStatus getEngineStatus() throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        android.os.Parcel _reply = android.os.Parcel.obtain();
        io.r2h.engine.api.model.EngineStatus _result;
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          boolean _status = mRemote.transact(Stub.TRANSACTION_getEngineStatus, _data, _reply, 0);
          _reply.readException();
          _result = _Parcel.readTypedObject(_reply, io.r2h.engine.api.model.EngineStatus.CREATOR);
        }
        finally {
          _reply.recycle();
          _data.recycle();
        }
        return _result;
      }
      // Returns the list of GGUF model files currently known to the model-manager.
      // An empty list is returned (not null) if no models are installed.
      @Override public java.util.List<io.r2h.engine.api.model.ModelInfo> listInstalledModels() throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        android.os.Parcel _reply = android.os.Parcel.obtain();
        java.util.List<io.r2h.engine.api.model.ModelInfo> _result;
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          boolean _status = mRemote.transact(Stub.TRANSACTION_listInstalledModels, _data, _reply, 0);
          _reply.readException();
          _result = _reply.createTypedArrayList(io.r2h.engine.api.model.ModelInfo.CREATOR);
        }
        finally {
          _reply.recycle();
          _data.recycle();
        }
        return _result;
      }
      // Submits a generation request. The engine queues it and begins processing
      // asynchronously. Progress and results are delivered via callback.
      //
      // Preconditions:
      //   - request.modelId must match a loaded model (isLoaded == true in ModelInfo).
      //   - request.requestId must be unique per client session. Duplicate IDs are
      //     rejected with EngineError(INTERNAL_ERROR).
      //   - Queue capacity is 10. Requests beyond capacity are rejected immediately
      //     with EngineError(QUEUE_FULL); callback.onError is called before return.
      //
      // The callback binder is held weakly. If the client process dies, the engine
      // detects the dead binder and cancels the associated request internally.
      @Override public void generate(io.r2h.engine.api.model.GenerateRequest request, io.r2h.engine.api.IR2hGenerateCallback callback) throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          _Parcel.writeTypedObject(_data, request, 0);
          _data.writeStrongInterface(callback);
          boolean _status = mRemote.transact(Stub.TRANSACTION_generate, _data, null, android.os.IBinder.FLAG_ONEWAY);
        }
        finally {
          _data.recycle();
        }
      }
      // Requests cancellation of an in-progress or queued generation.
      // If the request is found, the engine will deliver callback.onComplete with
      // finishReason == CANCELLED as the terminal event. No-op if requestId is unknown.
      @Override public void cancel(java.lang.String requestId) throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          _data.writeString(requestId);
          boolean _status = mRemote.transact(Stub.TRANSACTION_cancel, _data, null, android.os.IBinder.FLAG_ONEWAY);
        }
        finally {
          _data.recycle();
        }
      }
      // Instructs the engine to load the specified model into memory if not already
      // loaded, so that the first generate() call on that model is faster.
      // Fire-and-forget. No callback. Errors during warmup are silently absorbed;
      // they will surface as typed errors on the first generate() call.
      @Override public void warmup(java.lang.String modelId) throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          _data.writeString(modelId);
          boolean _status = mRemote.transact(Stub.TRANSACTION_warmup, _data, null, android.os.IBinder.FLAG_ONEWAY);
        }
        finally {
          _data.recycle();
        }
      }
    }
    static final int TRANSACTION_getApiVersion = (android.os.IBinder.FIRST_CALL_TRANSACTION + 0);
    static final int TRANSACTION_getEngineStatus = (android.os.IBinder.FIRST_CALL_TRANSACTION + 1);
    static final int TRANSACTION_listInstalledModels = (android.os.IBinder.FIRST_CALL_TRANSACTION + 2);
    static final int TRANSACTION_generate = (android.os.IBinder.FIRST_CALL_TRANSACTION + 3);
    static final int TRANSACTION_cancel = (android.os.IBinder.FIRST_CALL_TRANSACTION + 4);
    static final int TRANSACTION_warmup = (android.os.IBinder.FIRST_CALL_TRANSACTION + 5);
  }
  /** @hide */
  public static final java.lang.String DESCRIPTOR = "io.r2h.engine.api.IR2hEngineService";
  // The integer API version baked into this build of engine-api.
  // Clients compare this with their own compiled-in constant to detect mismatches.
  public static final int API_VERSION = 1;
  // Returns API_VERSION as declared above. Safe to call immediately after binding.
  public int getApiVersion() throws android.os.RemoteException;
  // Returns a snapshot of the engine's current operational state.
  // Never blocks. Returns UNAVAILABLE state if the engine is mid-initialization.
  public io.r2h.engine.api.model.EngineStatus getEngineStatus() throws android.os.RemoteException;
  // Returns the list of GGUF model files currently known to the model-manager.
  // An empty list is returned (not null) if no models are installed.
  public java.util.List<io.r2h.engine.api.model.ModelInfo> listInstalledModels() throws android.os.RemoteException;
  // Submits a generation request. The engine queues it and begins processing
  // asynchronously. Progress and results are delivered via callback.
  //
  // Preconditions:
  //   - request.modelId must match a loaded model (isLoaded == true in ModelInfo).
  //   - request.requestId must be unique per client session. Duplicate IDs are
  //     rejected with EngineError(INTERNAL_ERROR).
  //   - Queue capacity is 10. Requests beyond capacity are rejected immediately
  //     with EngineError(QUEUE_FULL); callback.onError is called before return.
  //
  // The callback binder is held weakly. If the client process dies, the engine
  // detects the dead binder and cancels the associated request internally.
  public void generate(io.r2h.engine.api.model.GenerateRequest request, io.r2h.engine.api.IR2hGenerateCallback callback) throws android.os.RemoteException;
  // Requests cancellation of an in-progress or queued generation.
  // If the request is found, the engine will deliver callback.onComplete with
  // finishReason == CANCELLED as the terminal event. No-op if requestId is unknown.
  public void cancel(java.lang.String requestId) throws android.os.RemoteException;
  // Instructs the engine to load the specified model into memory if not already
  // loaded, so that the first generate() call on that model is faster.
  // Fire-and-forget. No callback. Errors during warmup are silently absorbed;
  // they will surface as typed errors on the first generate() call.
  public void warmup(java.lang.String modelId) throws android.os.RemoteException;
  /** @hide */
  static class _Parcel {
    static private <T> T readTypedObject(
        android.os.Parcel parcel,
        android.os.Parcelable.Creator<T> c) {
      if (parcel.readInt() != 0) {
          return c.createFromParcel(parcel);
      } else {
          return null;
      }
    }
    static private <T extends android.os.Parcelable> void writeTypedObject(
        android.os.Parcel parcel, T value, int parcelableFlags) {
      if (value != null) {
        parcel.writeInt(1);
        value.writeToParcel(parcel, parcelableFlags);
      } else {
        parcel.writeInt(0);
      }
    }
    static private <T extends android.os.Parcelable> void writeTypedList(
        android.os.Parcel parcel, java.util.List<T> value, int parcelableFlags) {
      if (value == null) {
        parcel.writeInt(-1);
      } else {
        int N = value.size();
        int i = 0;
        parcel.writeInt(N);
        while (i < N) {
    writeTypedObject(parcel, value.get(i), parcelableFlags);
          i++;
        }
      }
    }
  }
}
