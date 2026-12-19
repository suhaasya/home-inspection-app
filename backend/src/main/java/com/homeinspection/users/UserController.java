package com.homeinspection.users;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.web.CursorPageRequest;
import com.homeinspection.common.web.CursorListResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public CursorListResponse<UserResponse> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserRole role,
            @RequestParam(name = "is_active", required = false) Boolean isActive,
            @RequestParam(required = false) Integer limit,
            @RequestParam(name = "starting_after", required = false) String startingAfter,
            @RequestParam(name = "ending_before", required = false) String endingBefore
    ) {
        CursorPageRequest pageRequest = CursorPageRequest.of(limit, startingAfter, endingBefore);
        return userService.listUsers(search, role, isActive, pageRequest);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public UserDtos.CreatedUserResponse createUser(@Valid @RequestBody UserDtos.CreateUserRequest request) {
        return userService.createUser(request);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDtos.UserDetailResponse getUser(@PathVariable String id) {
        return userService.getUser(id);
    }

    @PatchMapping("/me")
    public UserResponse updateMyProfile(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody UserDtos.UpdateMyProfileRequest request
    ) {
        return userService.updateMyProfile(principal.id(), request);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateUser(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody UserDtos.UpdateUserRequest request
    ) {
        return userService.updateUser(id, principal.id(), request);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse deactivateUser(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return userService.deactivateUser(id, principal.id());
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse activateUser(@PathVariable String id) {
        return userService.activateUser(id);
    }

    @PostMapping("/{id}/reset_password")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDtos.PasswordResetResponse resetPassword(
            @PathVariable String id,
            @Valid @RequestBody(required = false) UserDtos.ResetPasswordRequest request
    ) {
        return userService.resetPassword(id, request);
    }
}
