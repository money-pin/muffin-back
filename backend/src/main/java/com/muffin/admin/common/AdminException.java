package com.muffin.admin.common;

import com.muffin.global.apiPayload.exception.GeneralException;

public class AdminException extends GeneralException {

    public AdminException(AdminErrorCode errorCode) {
        super(errorCode);
    }
}
