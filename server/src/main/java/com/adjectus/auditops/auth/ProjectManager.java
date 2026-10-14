package com.adjectus.auditops.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.common.entity.Employee;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "project_managers")
public class ProjectManager extends Employee {
}
