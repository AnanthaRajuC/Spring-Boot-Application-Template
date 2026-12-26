package io.github.anantharajuc.sbat.core_backend.user.model.dto;

import java.util.List;

import io.github.anantharajuc.sbat.core_backend.security.user.model.Permission;
import io.github.anantharajuc.sbat.core_backend.security.user.model.Role;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;

/** A user as the API shows it. Only what is listed here goes out, never the password or the account flags. */
public record UserDTO(Long id, String createdBy, String username, String email, List<RoleView> roles)
{
	public record RoleView(Long id, String name, List<PermissionView> permissions)
	{
		static RoleView from(Role role)
		{
			return new RoleView(role.getId(), role.getName(), role.getPermissions().stream().map(PermissionView::from).toList());
		}
	}

	public record PermissionView(Long id, String name)
	{
		static PermissionView from(Permission permission)
		{
			return new PermissionView(permission.getId(), permission.getName());
		}
	}

	public static UserDTO from(User user)
	{
		return new UserDTO(user.getId(), user.getCreatedBy(), user.getUsername(), user.getEmail(),
				user.getRoles().stream().map(RoleView::from).toList());
	}
}
