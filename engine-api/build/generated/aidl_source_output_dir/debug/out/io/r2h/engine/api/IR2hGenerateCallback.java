/*
 * This file is auto-generated.  DO NOT MODIFY.
 * Using: C:\Users\relat\AppData\Local\Android\Sdk\build-tools\35.0.0\aidl.exe -pC:\Users\relat\AppData\Local\Android\Sdk\platforms\android-36\framework.aidl -oE:\Projects\r2h-ai-engine\engine-api\build\generated\aidl_source_output_dir\debug\out -IE:\Projects\r2h-ai-engine\engine-api\src\main\aidl -IE:\Projects\r2h-ai-engine\engine-api\src\debug\aidl -dC:\Users\relat\AppData\Local\Temp\aidl16789597512368367784.d E:\Projects\r2h-ai-engine\engine-api\src\main\aidl\io\r2h\engine\api\IR2hGenerateCallback.aidl
 */
package io.r2h.engine.api;
public interface IR2hGenerateCallback extends android.os.IInterface
{
  /** Default implementation for IR2hGenerateCallback. */
  public static class Default implements io.r2h.engine.api.IR2hGenerateCallback
  {
    // Delivers a single incremental token chunk during streaming generation.
    // Only called when GenerateRequest.streaming == true.
    // Never called after onComplete or onError for the same requestId.
    @Override public void onToken(java.lang.String requestId, java.lang.String token) throws android.os.RemoteException
    {
    }
    // Terminal success callback. Called exactly once per request.
    // For non-streaming requests, response.outputText holds the full generation.
    // For streaming requests, response.outputText is empty; aggregate onToken chunks.
    // response.finishReason == CANCELLED when the request was cancelled via cancel().
    @Override public void onComplete(java.lang.String requestId, io.r2h.engine.api.model.GenerateResponse response) throws android.os.RemoteException
    {
    }
    // Terminal failure callback. Called exactly once per request if a non-recoverable
    // error occurs. Not called if onComplete was already delivered.
    @Override public void onError(java.lang.String requestId, io.r2h.engine.api.model.EngineError error) throws android.os.RemoteException
    {
    }
    @Override
    public android.os.IBinder asBinder() {
      return null;
    }
  }
  /** Local-side IPC implementation stub class. */
  public static abstract class Stub extends android.os.Binder implements io.r2h.engine.api.IR2hGenerateCallback
  {
    /** Construct the stub at attach it to the interface. */
    @SuppressWarnings("this-escape")
    public Stub()
    {
      this.attachInterface(this, DESCRIPTOR);
    }
    /**
     * Cast an IBinder object into an io.r2h.engine.api.IR2hGenerateCallback interface,
     * generating a proxy if needed.
     */
    public static io.r2h.engine.api.IR2hGenerateCallback asInterface(android.os.IBinder obj)
    {
      if ((obj==null)) {
        return null;
      }
      android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
      if (((iin!=null)&&(iin instanceof io.r2h.engine.api.IR2hGenerateCallback))) {
        return ((io.r2h.engine.api.IR2hGenerateCallback)iin);
      }
      return new io.r2h.engine.api.IR2hGenerateCallback.Stub.Proxy(obj);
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
        case TRANSACTION_onToken:
        {
          java.lang.String _arg0;
          _arg0 = data.readString();
          java.lang.String _arg1;
          _arg1 = data.readString();
          this.onToken(_arg0, _arg1);
          break;
        }
        case TRANSACTION_onComplete:
        {
          java.lang.String _arg0;
          _arg0 = data.readString();
          io.r2h.engine.api.model.GenerateResponse _arg1;
          _arg1 = _Parcel.readTypedObject(data, io.r2h.engine.api.model.GenerateResponse.CREATOR);
          this.onComplete(_arg0, _arg1);
          break;
        }
        case TRANSACTION_onError:
        {
          java.lang.String _arg0;
          _arg0 = data.readString();
          io.r2h.engine.api.model.EngineError _arg1;
          _arg1 = _Parcel.readTypedObject(data, io.r2h.engine.api.model.EngineError.CREATOR);
          this.onError(_arg0, _arg1);
          break;
        }
        default:
        {
          return super.onTransact(code, data, reply, flags);
        }
      }
      return true;
    }
    private static class Proxy implements io.r2h.engine.api.IR2hGenerateCallback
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
      // Delivers a single incremental token chunk during streaming generation.
      // Only called when GenerateRequest.streaming == true.
      // Never called after onComplete or onError for the same requestId.
      @Override public void onToken(java.lang.String requestId, java.lang.String token) throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          _data.writeString(requestId);
          _data.writeString(token);
          boolean _status = mRemote.transact(Stub.TRANSACTION_onToken, _data, null, android.os.IBinder.FLAG_ONEWAY);
        }
        finally {
          _data.recycle();
        }
      }
      // Terminal success callback. Called exactly once per request.
      // For non-streaming requests, response.outputText holds the full generation.
      // For streaming requests, response.outputText is empty; aggregate onToken chunks.
      // response.finishReason == CANCELLED when the request was cancelled via cancel().
      @Override public void onComplete(java.lang.String requestId, io.r2h.engine.api.model.GenerateResponse response) throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          _data.writeString(requestId);
          _Parcel.writeTypedObject(_data, response, 0);
          boolean _status = mRemote.transact(Stub.TRANSACTION_onComplete, _data, null, android.os.IBinder.FLAG_ONEWAY);
        }
        finally {
          _data.recycle();
        }
      }
      // Terminal failure callback. Called exactly once per request if a non-recoverable
      // error occurs. Not called if onComplete was already delivered.
      @Override public void onError(java.lang.String requestId, io.r2h.engine.api.model.EngineError error) throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          _data.writeString(requestId);
          _Parcel.writeTypedObject(_data, error, 0);
          boolean _status = mRemote.transact(Stub.TRANSACTION_onError, _data, null, android.os.IBinder.FLAG_ONEWAY);
        }
        finally {
          _data.recycle();
        }
      }
    }
    static final int TRANSACTION_onToken = (android.os.IBinder.FIRST_CALL_TRANSACTION + 0);
    static final int TRANSACTION_onComplete = (android.os.IBinder.FIRST_CALL_TRANSACTION + 1);
    static final int TRANSACTION_onError = (android.os.IBinder.FIRST_CALL_TRANSACTION + 2);
  }
  /** @hide */
  public static final java.lang.String DESCRIPTOR = "io.r2h.engine.api.IR2hGenerateCallback";
  // Delivers a single incremental token chunk during streaming generation.
  // Only called when GenerateRequest.streaming == true.
  // Never called after onComplete or onError for the same requestId.
  public void onToken(java.lang.String requestId, java.lang.String token) throws android.os.RemoteException;
  // Terminal success callback. Called exactly once per request.
  // For non-streaming requests, response.outputText holds the full generation.
  // For streaming requests, response.outputText is empty; aggregate onToken chunks.
  // response.finishReason == CANCELLED when the request was cancelled via cancel().
  public void onComplete(java.lang.String requestId, io.r2h.engine.api.model.GenerateResponse response) throws android.os.RemoteException;
  // Terminal failure callback. Called exactly once per request if a non-recoverable
  // error occurs. Not called if onComplete was already delivered.
  public void onError(java.lang.String requestId, io.r2h.engine.api.model.EngineError error) throws android.os.RemoteException;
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
  }
}
