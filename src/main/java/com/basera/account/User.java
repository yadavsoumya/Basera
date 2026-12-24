package com.basera.account;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

	enum Role { STUDENT, OWNER, ADMIN }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	String email;

	String passwordHash;

	@Enumerated(EnumType.STRING)
	Role role;

	protected User() {
	}

	User(String email, String passwordHash, Role role) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.role = role;
	}

}
