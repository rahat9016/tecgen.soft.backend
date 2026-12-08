package com.tecgensoft.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.Set;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Getter
@Setter
@Schema(
        name = "PatchUserPlatformRolesRequest",
        description = "Replaces the user's full platform role set. System role assignments cannot be removed."
)
public class PatchUserPlatformRolesRequest {

    @NotNull(message = "roleIds is required")
    @Schema(
            description = "Full set of platform role IDs to assign. Pass an empty set to remove all non-system roles.",
            requiredMode = REQUIRED,
            example = "[\"018e1b2c-0000-7000-8000-000000000001\"]"
    )
    private Set<@NotNull(message = "roleIds must not contain null") UUID> roleIds;
}
