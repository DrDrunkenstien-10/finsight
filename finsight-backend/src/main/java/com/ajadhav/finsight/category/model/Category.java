package com.ajadhav.finsight.category.model;

import com.ajadhav.finsight.category.enums.CategoryKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Groups income or expense transactions. The kind never changes, because existing transactions depend on it. */
@Entity
public class Category {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String name;

	@Enumerated(EnumType.STRING)
	private CategoryKind kind;

	@Column(name = "is_system")
	private boolean system;

	@CreationTimestamp
	private Instant createdAt;

	@UpdateTimestamp
	private Instant updatedAt;

	protected Category() {
	}

	public Category(String name, CategoryKind kind) {
		this.name = name;
		this.kind = kind;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public CategoryKind getKind() {
		return kind;
	}

	/** Whether this is the Uncategorised category of its kind (CAT-5). */
	public boolean isSystem() {
		return system;
	}

}
