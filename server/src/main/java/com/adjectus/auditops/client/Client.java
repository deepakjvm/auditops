package com.adjectus.auditops.client;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.ProjectManager;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "clients")
public class Client {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private String name;
  private String regionalBizMgr;
  private String rbmNum;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "created_by_pm_id")
  private ProjectManager createdByPm;

  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "created_by_bh_id")
  private BusinessHead createdByBh;

  @Column(nullable = false)
  private Boolean active = true;
}
