package com.faris.island.system;

import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.RemoteException;

/**
 * Manual Binder interface equivalent to IIslandShellService.aidl so builds work
 * even on toolchains that do not run the AIDL code generator.
 */
public interface IIslandShellService extends IInterface {
    String DESCRIPTOR = "com.faris.island.system.IIslandShellService";

    Bundle execute(String command, int maxChars, int timeoutSeconds) throws RemoteException;

    void cancelAll() throws RemoteException;

    abstract class Stub extends Binder implements IIslandShellService {
        static final int TRANSACTION_execute = IBinder.FIRST_CALL_TRANSACTION;
        static final int TRANSACTION_cancelAll = IBinder.FIRST_CALL_TRANSACTION + 1;

        public Stub() {
            this.attachInterface(this, DESCRIPTOR);
        }

        public static IIslandShellService asInterface(IBinder obj) {
            if (obj == null) {
                return null;
            }
            IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            if (iin instanceof IIslandShellService) {
                return (IIslandShellService) iin;
            }
            return new Proxy(obj);
        }

        @Override
        public IBinder asBinder() {
            return this;
        }

        @Override
        public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            String descriptor = DESCRIPTOR;
            if (code >= IBinder.FIRST_CALL_TRANSACTION && code <= IBinder.LAST_CALL_TRANSACTION) {
                data.enforceInterface(descriptor);
            }
            switch (code) {
                case INTERFACE_TRANSACTION: {
                    reply.writeString(descriptor);
                    return true;
                }
                case TRANSACTION_execute: {
                    String arg0 = data.readString();
                    int arg1 = data.readInt();
                    int arg2 = data.readInt();
                    Bundle result = this.execute(arg0, arg1, arg2);
                    reply.writeNoException();
                    if (result != null) {
                        reply.writeInt(1);
                        result.writeToParcel(reply, Parcelable.PARCELABLE_WRITE_RETURN_VALUE);
                    } else {
                        reply.writeInt(0);
                    }
                    return true;
                }
                case TRANSACTION_cancelAll: {
                    this.cancelAll();
                    return true;
                }
                default: {
                    return super.onTransact(code, data, reply, flags);
                }
            }
        }

        private static class Proxy implements IIslandShellService {
            private final IBinder mRemote;

            Proxy(IBinder remote) {
                mRemote = remote;
            }

            @Override
            public IBinder asBinder() {
                return mRemote;
            }

            public String getInterfaceDescriptor() {
                return DESCRIPTOR;
            }

            @Override
            public Bundle execute(String command, int maxChars, int timeoutSeconds) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                Bundle result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeString(command);
                    data.writeInt(maxChars);
                    data.writeInt(timeoutSeconds);
                    mRemote.transact(TRANSACTION_execute, data, reply, 0);
                    reply.readException();
                    if (reply.readInt() != 0) {
                        result = Bundle.CREATOR.createFromParcel(reply);
                    } else {
                        result = null;
                    }
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public void cancelAll() throws RemoteException {
                Parcel data = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(TRANSACTION_cancelAll, data, null, IBinder.FLAG_ONEWAY);
                } finally {
                    data.recycle();
                }
            }
        }
    }
}
