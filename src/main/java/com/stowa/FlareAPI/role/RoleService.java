package com.stowa.FlareAPI.role;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class RoleService {

    private final RoleRepository roleRepository;
    private final FindByIndexNameSessionRepository<?> sessionRepository;

    List<PermissionResponse> permissions() {
        return Arrays.stream(Permission.values()).map(PermissionResponse::from).toList();
    }

    List<RoleResponse> findAll() {
        var counts =
                roleRepository.countAccountsByRole().stream()
                        .collect(
                                Collectors.toMap(
                                        RoleRepository.RoleAccountCount::getRoleId,
                                        RoleRepository.RoleAccountCount::getAccountCount));
        return roleRepository.findAllWithPermissions().stream()
                .map(role -> RoleResponse.from(role, counts.getOrDefault(role.getId(), 0L)))
                .toList();
    }

    RoleResponse findById(Long id) {
        var role = getById(id);
        return RoleResponse.from(role, roleRepository.countAccountsByRoleId(id));
    }

    @Transactional
    RoleResponse create(RoleRequest request) {
        var role = new Role();
        request.applyTo(role);
        return RoleResponse.from(roleRepository.saveAndFlush(role), 0L);
    }

    @Transactional
    RoleResponse update(Long id, RoleRequest request) {
        var role = getById(id);
        if (role.isSystemAdmin()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Nie można modyfikować roli systemowej administratora");
        }
        var previousPermissions = Set.copyOf(role.getPermissions());
        request.applyTo(role);
        roleRepository.saveAndFlush(role);
        if (!role.getPermissions().containsAll(previousPermissions)) {
            invalidateSessionsFor(id);
        }
        return RoleResponse.from(role, roleRepository.countAccountsByRoleId(id));
    }

    @Transactional
    void delete(Long id) {
        var role = getById(id);
        if (role.isSystemAdmin()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Nie można usunąć roli systemowej administratora");
        }
        roleRepository.delete(role);
        roleRepository.flush();
    }

    private Role getById(Long id) {
        return roleRepository
                .findWithPermissionsById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono roli"));
    }

    private void invalidateSessionsFor(Long roleId) {
        for (var accountId : roleRepository.findNonAdminAccountIdsByRoleId(roleId)) {
            sessionRepository
                    .findByPrincipalName(accountId.toString())
                    .keySet()
                    .forEach(sessionRepository::deleteById);
        }
    }
}
