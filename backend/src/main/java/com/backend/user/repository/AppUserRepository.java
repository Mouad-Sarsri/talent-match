package com.backend.user.repository;

import com.backend.user.entity.AppUser;
import com.backend.user.entity.Role;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, UUID>, JpaSpecificationExecutor<AppUser> {

    interface RoleCount {
        Role getRole();

        long getTotal();
    }

    @Query("select u.role as role, count(u) as total from AppUser u group by u.role")
    List<RoleCount> countByRole();
}
