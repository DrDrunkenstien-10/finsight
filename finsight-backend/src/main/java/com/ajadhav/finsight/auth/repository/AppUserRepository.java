package com.ajadhav.finsight.auth.repository;

import com.ajadhav.finsight.auth.model.AppUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

	/** Ignores case, because the column is {@code COLLATE NOCASE}. */
	Optional<AppUser> findByUsername(String username);

	/** The only user, if setup is complete. */
	Optional<AppUser> findFirstByOrderById();

}
