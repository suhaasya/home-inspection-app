package com.homeinspection.users;

import com.homeinspection.auth.RefreshTokenRepository;
import com.homeinspection.inspections.InspectionRepository;
import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.common.web.CursorPageRequest;
import com.homeinspection.common.web.StripeListResponse;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final InspectionRepository inspectionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PrefixedIdGenerator idGenerator;
    private final TemporaryPasswordGenerator temporaryPasswordGenerator;

    public UserService(
            UserRepository userRepository,
            InspectionRepository inspectionRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            PrefixedIdGenerator idGenerator,
            TemporaryPasswordGenerator temporaryPasswordGenerator
    ) {
        this.userRepository = userRepository;
        this.inspectionRepository = inspectionRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.idGenerator = idGenerator;
        this.temporaryPasswordGenerator = temporaryPasswordGenerator;
    }

    @Transactional(readOnly = true)
    public StripeListResponse<UserResponse> listUsers(
            String search,
            UserRole role,
            Boolean isActive,
            CursorPageRequest pageRequest
    ) {
        boolean reverseOrder = pageRequest.endingBefore() != null;
        Sort sort = reverseOrder ? Sort.by(Sort.Direction.ASC, "id") : Sort.by(Sort.Direction.DESC, "id");
        Specification<UserEntity> spec = buildFilterSpec(search, role, isActive, pageRequest);

        List<UserEntity> fetched = userRepository.findAll(
                spec,
                PageRequest.of(0, pageRequest.limit() + 1, sort)
        ).getContent();

        boolean hasMore = fetched.size() > pageRequest.limit();
        List<UserEntity> pageItems = new ArrayList<>(hasMore ? fetched.subList(0, pageRequest.limit()) : fetched);
        if (reverseOrder) {
            Collections.reverse(pageItems);
        }

        List<UserResponse> data = pageItems.stream().map(UserResponse::from).toList();
        return StripeListResponse.of("/v1/users", hasMore, data);
    }

    @Transactional
    public UserDtos.CreatedUserResponse createUser(UserDtos.CreateUserRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw ApiException.conflict(
                    "email_already_exists",
                    "A user with this email already exists.",
                    "email"
            );
        }

        String rawTempPassword = (request.temporaryPassword() == null || request.temporaryPassword().isBlank())
                ? temporaryPasswordGenerator.generate()
                : request.temporaryPassword();

        Instant now = Instant.now();
        UserEntity user = new UserEntity(
                idGenerator.generate(IdPrefix.USR),
                request.name().trim(),
                normalizedEmail,
                passwordEncoder.encode(rawTempPassword),
                trimToNull(request.phone()),
                trimToNull(request.licenseNumber()),
                request.role(),
                true,
                true,
                now
        );
        userRepository.save(user);
        return UserDtos.CreatedUserResponse.from(user, rawTempPassword);
    }

    @Transactional(readOnly = true)
    public UserDtos.UserDetailResponse getUser(String userId) {
        UserEntity user = findUserOrThrow(userId);
        long inspectionCount = inspectionRepository.countByInspector_IdAndDeletedAtIsNull(userId);
        return UserDtos.UserDetailResponse.from(user, inspectionCount);
    }

    @Transactional
    public UserResponse updateUser(String targetUserId, String actingAdminId, UserDtos.UpdateUserRequest request) {
        UserEntity user = findUserOrThrow(targetUserId);

        String name = user.getName();
        if (request.name() != null) {
            if (request.name().isBlank()) {
                throw ApiException.invalidRequest("parameter_invalid", "name must not be blank.", "name");
            }
            name = request.name().trim();
        }

        String email = user.getEmail();
        if (request.email() != null) {
            String normalizedEmail = normalizeEmail(request.email());
            if (!normalizedEmail.equals(user.getEmail()) && userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
                throw ApiException.conflict(
                        "email_already_exists",
                        "A user with this email already exists.",
                        "email"
                );
            }
            email = normalizedEmail;
        }

        UserRole role = user.getRole();
        if (request.role() != null && request.role() != user.getRole()) {
            if (targetUserId.equals(actingAdminId) && request.role() != UserRole.ADMIN) {
                throw ApiException.invalidRequest(
                        "self_action_forbidden",
                        "You cannot demote your own admin account.",
                        "role"
                );
            }
            if (user.getRole() == UserRole.ADMIN && user.isActive() && request.role() != UserRole.ADMIN) {
                ensureNotLastActiveAdmin();
            }
            role = request.role();
        }

        String phone = request.phone() != null ? trimToNull(request.phone()) : user.getPhone();
        String licenseNumber = request.licenseNumber() != null ? trimToNull(request.licenseNumber()) : user.getLicenseNumber();

        user.updateAdminFields(name, email, phone, licenseNumber, role, Instant.now());
        userRepository.save(user);
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse deactivateUser(String targetUserId, String actingAdminId) {
        if (targetUserId.equals(actingAdminId)) {
            throw ApiException.invalidRequest(
                    "self_action_forbidden",
                    "You cannot deactivate your own account.",
                    null
            );
        }
        UserEntity user = findUserOrThrow(targetUserId);
        if (user.getRole() == UserRole.ADMIN && user.isActive()) {
            ensureNotLastActiveAdmin();
        }

        Instant now = Instant.now();
        user.setActive(false, now);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse activateUser(String targetUserId) {
        UserEntity user = findUserOrThrow(targetUserId);
        user.setActive(true, Instant.now());
        userRepository.save(user);
        return UserResponse.from(user);
    }

    @Transactional
    public UserDtos.PasswordResetResponse resetPassword(String targetUserId, UserDtos.ResetPasswordRequest request) {
        UserEntity user = findUserOrThrow(targetUserId);
        String rawTempPassword = (request == null || request.temporaryPassword() == null || request.temporaryPassword().isBlank())
                ? temporaryPasswordGenerator.generate()
                : request.temporaryPassword();

        Instant now = Instant.now();
        user.updatePassword(passwordEncoder.encode(rawTempPassword), true, now);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);

        return new UserDtos.PasswordResetResponse(user.getId(), "password_reset", rawTempPassword, true);
    }

    @Transactional
    public UserResponse updateMyProfile(String currentUserId, UserDtos.UpdateMyProfileRequest request) {
        UserEntity user = findUserOrThrow(currentUserId);
        String name = user.getName();
        if (request.name() != null) {
            if (request.name().isBlank()) {
                throw ApiException.invalidRequest("parameter_invalid", "name must not be blank.", "name");
            }
            name = request.name().trim();
        }
        String phone = request.phone() != null ? trimToNull(request.phone()) : user.getPhone();
        String licenseNumber = request.licenseNumber() != null ? trimToNull(request.licenseNumber()) : user.getLicenseNumber();

        user.updateProfile(name, phone, licenseNumber, Instant.now());
        userRepository.save(user);
        return UserResponse.from(user);
    }

    private UserEntity findUserOrThrow(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("No such user: " + userId));
    }

    private void ensureNotLastActiveAdmin() {
        if (userRepository.countByRoleAndActiveTrue(UserRole.ADMIN) <= 1) {
            throw ApiException.conflict(
                    "last_admin_protected",
                    "Cannot remove or deactivate the last remaining active admin.",
                    null
            );
        }
    }

    private static Specification<UserEntity> buildFilterSpec(
            String search,
            UserRole role,
            Boolean isActive,
            CursorPageRequest pageRequest
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (isActive != null) {
                predicates.add(cb.equal(root.get("active"), isActive));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("licenseNumber"), "")), pattern)
                ));
            }
            if (pageRequest.startingAfter() != null) {
                predicates.add(cb.lessThan(root.get("id"), pageRequest.startingAfter()));
            }
            if (pageRequest.endingBefore() != null) {
                predicates.add(cb.greaterThan(root.get("id"), pageRequest.endingBefore()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
