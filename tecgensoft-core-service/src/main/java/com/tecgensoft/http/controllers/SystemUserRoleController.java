package com.tecgensoft.http.controllers;

import com.tecgensoft.http.dtos.requests.AssignUserPlatformRoleRequest;
import com.tecgensoft.http.dtos.requests.PatchUserPlatformRolesRequest;
import com.tecgensoft.http.dtos.responses.RoleResponse;
import com.tecgensoft.http.dtos.responses.SuccessResponse;
import com.tecgensoft.http.dtos.responses.UserPlatformRoleResponse;
import com.tecgensoft.service.RoleService;
import com.tecgensoft.service.entities.UserPlatformRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static com.tecgensoft.common.utils.Constants.*;

@Tag(
        name = "System User Roles",
        description = "APIs for assigning and removing platform roles from users"
)
@RestController
@RequestMapping(API_BASE + SYSTEM + USERS + USER_ID + ROLES)
@RequiredArgsConstructor
public class SystemUserRoleController {

    private final RoleService roleService;

    @GetMapping
    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'USER_READ')")
    @Operation(
            summary = "Get platform roles assigned to a user",
            responses = {
                    @ApiResponse(responseCode = "200", description = "User roles retrieved successfully"),
                    @ApiResponse(responseCode = "401", description = "Authentication required"),
                    @ApiResponse(responseCode = "403", description = "USER_READ permission required"),
                    @ApiResponse(responseCode = "404", description = "User not found")
            }
    )
    public ResponseEntity<SuccessResponse<List<RoleResponse>>> getUserPlatformRoles(
            @PathVariable("userId") UUID userId
    ) {
        List<RoleResponse> roles = roleService.getUserPlatformRoles(userId).stream()
                .map(RoleResponse::new)
                .toList();

        return ResponseEntity.ok(SuccessResponse.of("User roles retrieved successfully", roles));
    }

    @PatchMapping(consumes = "application/json")
    @PreAuthorize(
            "@permissionAuthorizationService.hasPermission(authentication, 'USER_ROLE_ASSIGN')"
    )
    @Operation(
            summary = "Replace all platform roles for a user",
            description = "Replaces the user's current platform role set. System role assignments cannot be removed. "
                    + "Removing any role also requires USER_ROLE_REMOVE.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Platform roles updated successfully"),
                    @ApiResponse(responseCode = "400", description = "Invalid request"),
                    @ApiResponse(responseCode = "401", description = "Authentication required"),
                    @ApiResponse(responseCode = "403", description = "Permission denied"),
                    @ApiResponse(responseCode = "404", description = "User or role not found")
            }
    )
    public ResponseEntity<SuccessResponse<List<UserPlatformRoleResponse>>> replaceUserPlatformRoles(
            Authentication authentication,
            @PathVariable("userId") UUID userId,
            @Valid @RequestBody PatchUserPlatformRolesRequest request
    ) {
        UUID callerId = UUID.fromString(authentication.getName());

        List<UserPlatformRoleResponse> response = roleService
                .replaceUserPlatformRoles(callerId, userId, request.getRoleIds())
                .stream()
                .map(UserPlatformRoleResponse::new)
                .toList();

        return ResponseEntity.ok(
                SuccessResponse.of("Platform roles updated successfully", response)
        );
    }

    @PostMapping(consumes = "application/json")
    @PreAuthorize(
            "@permissionAuthorizationService.hasPermission(authentication, 'USER_ROLE_ASSIGN')"
    )
    @Operation(
            summary = "Assign a platform role to a user",
            description = "Assigns an existing platform role without removing the user's other roles.",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Platform role assigned successfully"
                    ),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Invalid request"
                    ),
                    @ApiResponse(
                            responseCode = "401",
                            description = "Authentication required"
                    ),
                    @ApiResponse(
                            responseCode = "403",
                            description = "Permission denied"
                    ),
                    @ApiResponse(
                            responseCode = "404",
                            description = "User or platform role not found"
                    )
            }
    )
    public ResponseEntity<SuccessResponse<UserPlatformRoleResponse>>
    assignUserPlatformRole(
            Authentication authentication,
            @PathVariable("userId") UUID userId,
            @Valid @RequestBody AssignUserPlatformRoleRequest request
    ) {
        UUID callerId = UUID.fromString(authentication.getName());

        UserPlatformRole mapping = roleService.assignUserPlatformRole(
                callerId,
                request.toEntity(userId)
        );

        return ResponseEntity.ok(
                SuccessResponse.of(
                        "Platform role assigned successfully",
                        new UserPlatformRoleResponse(mapping)
                )
        );
    }

    @DeleteMapping(ROLE_ID)
    @PreAuthorize(
            "@permissionAuthorizationService.hasPermission(authentication, 'USER_ROLE_REMOVE')"
    )
    @Operation(
            summary = "Remove a platform role from a user",
            description = "Removes the user-role mapping while keeping the role itself.",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Platform role removed successfully"
                    ),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Invalid request"
                    ),
                    @ApiResponse(
                            responseCode = "401",
                            description = "Authentication required"
                    ),
                    @ApiResponse(
                            responseCode = "403",
                            description = "Permission denied"
                    ),
                    @ApiResponse(
                            responseCode = "404",
                            description = "User or platform role not found"
                    )
            }
    )
    public ResponseEntity<SuccessResponse<UserPlatformRoleResponse>>
    removeUserPlatformRole(
            Authentication authentication,
            @PathVariable("userId") UUID userId,
            @PathVariable("roleId") UUID roleId
    ) {
        UUID callerId = UUID.fromString(authentication.getName());

        UserPlatformRole mapping = roleService.removeUserPlatformRole(
                callerId,
                new UserPlatformRole(userId, roleId)
        );

        return ResponseEntity.ok(
                SuccessResponse.of(
                        "Platform role removed successfully",
                        new UserPlatformRoleResponse(mapping)
                )
        );
    }
}