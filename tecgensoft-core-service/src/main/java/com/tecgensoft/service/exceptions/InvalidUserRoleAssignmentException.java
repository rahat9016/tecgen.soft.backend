package com.tecgensoft.service.exceptions;

import com.tecgensoft.common.exceptions.BusinessException;

public class InvalidUserRoleAssignmentException extends BusinessException {

    public InvalidUserRoleAssignmentException(Object... params) {
        super("invalidUserRoleAssignment", params);
    }
}
