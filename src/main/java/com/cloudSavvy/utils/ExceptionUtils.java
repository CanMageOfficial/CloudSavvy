package com.cloudSavvy.utils;

import java.net.UnknownHostException;

public class ExceptionUtils {

    public static boolean isUnknownHost(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof UnknownHostException) {
                return true;
            }
        }
        return false;
    }
}
