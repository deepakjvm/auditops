package com.adjectus.auditops.businesshead;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.businesshead.dto.AuditKpiDto;
import com.adjectus.auditops.businesshead.dto.BusinessHeadClientMetricDto;
import com.adjectus.auditops.businesshead.dto.BusinessHeadDashboardResponse;
import com.adjectus.auditops.businesshead.dto.CityDistributionDto;
import com.adjectus.auditops.businesshead.dto.EcosystemKpiDto;
import com.adjectus.auditops.businesshead.dto.FinancialKpiDto;
import com.adjectus.auditops.businesshead.dto.PmWorkloadDto;
import com.adjectus.auditops.businesshead.dto.WorkforceKpiDto;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.VendorRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessHeadService {

  @PersistenceContext private final EntityManager em;

  private final ProjectMgrRepository projectMgrRepo;
  private final InternalAuditorRepository employeeRepo;
  private final FreelancerRepository freelancerRepo;
  private final VendorRepository vendorRepo;
  private final VariableRepository variableRepo;
  private final ClientRepository clientRepo;
  private final BrandRepository brandRepo;
  private final CityRepository cityRepo;

  @Transactional(readOnly = true)
  public BusinessHeadDashboardResponse getDashboard(LocalDate from, LocalDate to) {
    AuditKpiDto auditKpis = getAuditKpis(from, to);
    FinancialKpiDto financialKpis = getFinancialKpis(from, to);
    WorkforceKpiDto workforceKpis = getWorkforceKpis();
    EcosystemKpiDto ecosystemKpis = getEcosystemKpis();
    List<PmWorkloadDto> pmWorkloads = getPmWorkloads(from, to);
    List<BusinessHeadClientMetricDto> topClients = getTopClients(from, to);
    List<CityDistributionDto> cityDistribution = getCityDistribution(from, to);

    return new BusinessHeadDashboardResponse(
        auditKpis,
        financialKpis,
        workforceKpis,
        ecosystemKpis,
        pmWorkloads,
        topClients,
        cityDistribution);
  }

  @Transactional(readOnly = true)
  public List<PmWorkloadDto> getProjectManagers(LocalDate from, LocalDate to) {
    return getProjectManagers(from, to, null);
  }

  @Transactional(readOnly = true)
  public List<PmWorkloadDto> getProjectManagers(LocalDate from, LocalDate to, Boolean isOyo) {
    List<PmWorkloadDto> list = getPmWorkloads(from, to);
    if (isOyo != null) {
      return list.stream().filter(pm -> isOyo.equals(pm.isOyo())).toList();
    }
    return list;
  }

  private WorkforceKpiDto getWorkforceKpis() {
    long pmCount = projectMgrRepo.count();
    long empCount = employeeRepo.count();
    long freeCount = freelancerRepo.count();
    long vendorCount = vendorRepo.count();
    long varCount = variableRepo.count();
    long totalField = empCount + freeCount + varCount;

    return new WorkforceKpiDto(pmCount, empCount, freeCount, vendorCount, varCount, totalField);
  }

  private EcosystemKpiDto getEcosystemKpis() {
    long clients = clientRepo.count();
    long brands = brandRepo.count();
    long cities = cityRepo.count();

    return new EcosystemKpiDto(clients, brands, cities);
  }

  private AuditKpiDto getAuditKpis(LocalDate from, LocalDate to) {
    boolean hasDates = from != null && to != null;

    String sql =
        """
        SELECT
          COUNT(a.id) AS total_audits,
          COUNT(a.id) FILTER (WHERE a.completed_id IS NOT NULL) AS completed_audits,
          COUNT(a.id) FILTER (WHERE a.cancelled_id IS NOT NULL) AS cancelled_audits,
          COUNT(a.id) FILTER (WHERE a.completed_id IS NULL AND a.cancelled_id IS NULL AND (
            a.vendor_id IS NOT NULL
            OR EXISTS (SELECT 1 FROM assigned_employees ae WHERE ae.audit_id = a.id)
            OR EXISTS (SELECT 1 FROM assigned_freelancers af WHERE af.audit_id = a.id)
            OR EXISTS (SELECT 1 FROM assigned_variables av WHERE av.audit_id = a.id)
            OR EXISTS (SELECT 1 FROM assigned_vendors avn WHERE avn.audit_id = a.id)
          )) AS active_audits,
          COUNT(a.id) FILTER (WHERE a.completed_id IS NULL AND a.cancelled_id IS NULL AND a.scheduled_date IS NOT NULL AND (
            a.vendor_id IS NULL
            AND NOT EXISTS (SELECT 1 FROM assigned_employees ae WHERE ae.audit_id = a.id)
            AND NOT EXISTS (SELECT 1 FROM assigned_freelancers af WHERE af.audit_id = a.id)
            AND NOT EXISTS (SELECT 1 FROM assigned_variables av WHERE av.audit_id = a.id)
            AND NOT EXISTS (SELECT 1 FROM assigned_vendors av WHERE av.audit_id = a.id)
          )) AS scheduled_audits,
          COUNT(a.id) FILTER (WHERE a.cancelled_id IS NULL AND a.scheduled_date IS NULL) AS pending_audits,
          COALESCE(SUM(a.stock_qty), 0) AS total_stock_qty,
          COALESCE(SUM(a.stock_value), 0) AS total_stock_value
        FROM audits a
        """
            + (hasDates
                ? " LEFT JOIN proforma_invoices pi ON a.proforma_id = pi.id WHERE (a.scheduled_date BETWEEN :from AND :to OR (a.scheduled_date IS NULL AND pi.creation_date BETWEEN :from AND :to))"
                : "");

    Query query = em.createNativeQuery(sql);
    if (hasDates) {
      query.setParameter("from", from);
      query.setParameter("to", to);
    }

    Object[] row = (Object[]) query.getSingleResult();
    long total = toLong(row[0]);
    long completed = toLong(row[1]);
    long cancelled = toLong(row[2]);
    long active = toLong(row[3]);
    long scheduled = toLong(row[4]);
    long pending = toLong(row[5]);
    long stockQty = toLong(row[6]);
    long stockVal = toLong(row[7]);

    long effective = total - cancelled;
    double rate = effective > 0 ? Math.round((completed * 100.0 / effective) * 10.0) / 10.0 : 0.0;

    return new AuditKpiDto(
        total, completed, active, scheduled, pending, cancelled, rate, stockQty, stockVal);
  }

  private FinancialKpiDto getFinancialKpis(LocalDate from, LocalDate to) {
    boolean hasDates = from != null && to != null;

    String sql =
        """
        SELECT
          COUNT(pi.id) AS total_proformas,
          COALESCE(SUM(pi.amount), 0) AS total_amount,
          COALESCE(SUM(pi.gst), 0) AS total_gst
        FROM proforma_invoices pi
        """
            + (hasDates ? " WHERE pi.creation_date BETWEEN :from AND :to" : "");

    Query query = em.createNativeQuery(sql);
    if (hasDates) {
      query.setParameter("from", from);
      query.setParameter("to", to);
    }

    Object[] row = (Object[]) query.getSingleResult();
    long proformas = toLong(row[0]);
    long amount = toLong(row[1]);
    long gst = toLong(row[2]);
    long gross = amount + gst;

    return new FinancialKpiDto(proformas, amount, gst, gross);
  }

  @SuppressWarnings("unchecked")
  private List<PmWorkloadDto> getPmWorkloads(LocalDate from, LocalDate to) {
    boolean hasDates = from != null && to != null;

    String sql =
        """
        WITH pm_audits AS (
          SELECT
            pi.project_manager_id,
            COUNT(a.id) AS total_audits,
            COUNT(a.id) FILTER (WHERE a.completed_id IS NOT NULL) AS completed_audits,
            COUNT(a.id) FILTER (WHERE a.cancelled_id IS NOT NULL) AS cancelled_audits,
            COUNT(a.id) FILTER (WHERE a.completed_id IS NULL AND a.cancelled_id IS NULL AND (
              a.vendor_id IS NOT NULL
              OR EXISTS (SELECT 1 FROM assigned_employees ae WHERE ae.audit_id = a.id)
              OR EXISTS (SELECT 1 FROM assigned_freelancers af WHERE af.audit_id = a.id)
              OR EXISTS (SELECT 1 FROM assigned_variables av WHERE av.audit_id = a.id)
              OR EXISTS (SELECT 1 FROM assigned_vendors avn WHERE avn.audit_id = a.id)
            )) AS active_audits,
            COUNT(a.id) FILTER (WHERE a.completed_id IS NULL AND a.cancelled_id IS NULL AND a.scheduled_date IS NOT NULL AND (
              a.vendor_id IS NULL
              AND NOT EXISTS (SELECT 1 FROM assigned_employees ae WHERE ae.audit_id = a.id)
              AND NOT EXISTS (SELECT 1 FROM assigned_freelancers af WHERE af.audit_id = a.id)
              AND NOT EXISTS (SELECT 1 FROM assigned_variables av WHERE av.audit_id = a.id)
              AND NOT EXISTS (SELECT 1 FROM assigned_vendors avn WHERE avn.audit_id = a.id)
            )) AS scheduled_audits,
            COUNT(a.id) FILTER (WHERE a.completed_id IS NULL AND a.cancelled_id IS NULL AND a.scheduled_date IS NULL) AS pending_audits
          FROM audits a
          JOIN proforma_invoices pi ON a.proforma_id = pi.id
        """
            + (hasDates
                ? " WHERE (a.scheduled_date BETWEEN :from AND :to OR (a.scheduled_date IS NULL AND pi.creation_date BETWEEN :from AND :to)) "
                : " ")
            + """
          GROUP BY pi.project_manager_id
        ),
        pm_proformas AS (
          SELECT
            pi.project_manager_id,
            COUNT(pi.id) AS proforma_count,
            COALESCE(SUM(pi.amount), 0) AS total_amount,
            COALESCE(SUM(pi.gst), 0) AS total_gst
          FROM proforma_invoices pi
        """
            + (hasDates ? " WHERE pi.creation_date BETWEEN :from AND :to " : " ")
            + """
          GROUP BY pi.project_manager_id
        )
        SELECT
          pm.id,
          pm.name,
          pm.email,
          pm.avatar,
          pm.role,
          COALESCE(pa.total_audits, 0) AS total_audits,
          COALESCE(pa.completed_audits, 0) AS completed_audits,
          COALESCE(pa.active_audits, 0) AS active_audits,
          COALESCE(pa.scheduled_audits, 0) AS scheduled_audits,
          COALESCE(pa.pending_audits, 0) AS pending_audits,
          COALESCE(pa.cancelled_audits, 0) AS cancelled_audits,
          COALESCE(pp.proforma_count, 0) AS proforma_count,
          COALESCE(pp.total_amount, 0) AS total_amount,
          COALESCE(pp.total_gst, 0) AS total_gst,
          pm.is_oyo
        FROM project_managers pm
        LEFT JOIN pm_audits pa ON pa.project_manager_id = pm.id
        LEFT JOIN pm_proformas pp ON pp.project_manager_id = pm.id
        ORDER BY COALESCE(pa.total_audits, 0) DESC, pm.name ASC
        """;

    Query query = em.createNativeQuery(sql);
    if (hasDates) {
      query.setParameter("from", from);
      query.setParameter("to", to);
    }

    List<Object[]> rows = query.getResultList();
    List<PmWorkloadDto> result = new ArrayList<>();

    for (Object[] row : rows) {
      Long id = toLongObj(row[0]);
      String name = (String) row[1];
      String email = (String) row[2];
      String avatar = (String) row[3];
      String role = (String) row[4];
      long totalAudits = toLong(row[5]);
      long completedAudits = toLong(row[6]);
      long activeAudits = toLong(row[7]);
      long scheduledAudits = toLong(row[8]);
      long pendingAudits = toLong(row[9]);
      long cancelledAudits = toLong(row[10]);
      long proformaCount = toLong(row[11]);
      long totalAmount = toLong(row[12]);
      long totalGst = toLong(row[13]);
      Boolean isOyo = toBoolean(row[14]);

      long effective = totalAudits - cancelledAudits;
      double rate =
          effective > 0
              ? Math.round((completedAudits * 100.0 / effective) * 10.0) / 10.0
              : 0.0;

      result.add(
          new PmWorkloadDto(
              id,
              name,
              email,
              avatar,
              role,
              isOyo,
              totalAudits,
              completedAudits,
              activeAudits,
              scheduledAudits,
              pendingAudits,
              cancelledAudits,
              rate,
              proformaCount,
              totalAmount,
              totalGst));
    }

    return result;
  }

  @SuppressWarnings("unchecked")
  private List<BusinessHeadClientMetricDto> getTopClients(LocalDate from, LocalDate to) {
    boolean hasDates = from != null && to != null;

    String sql =
        """
        SELECT
          c.id,
          c.name,
          COUNT(a.id) AS total_audits,
          COUNT(a.id) FILTER (WHERE a.completed_id IS NOT NULL) AS completed_audits,
          COUNT(a.id) FILTER (WHERE a.completed_id IS NULL AND a.cancelled_id IS NULL AND (
            a.vendor_id IS NOT NULL
            OR EXISTS (SELECT 1 FROM assigned_employees ae WHERE ae.audit_id = a.id)
            OR EXISTS (SELECT 1 FROM assigned_freelancers af WHERE af.audit_id = a.id)
            OR EXISTS (SELECT 1 FROM assigned_variables av WHERE av.audit_id = a.id)
            OR EXISTS (SELECT 1 FROM assigned_vendors avn WHERE avn.audit_id = a.id)
          )) AS active_audits,
          COUNT(a.id) FILTER (WHERE a.completed_id IS NULL AND a.cancelled_id IS NULL AND a.scheduled_date IS NULL) AS pending_audits,
          COALESCE(SUM(pi.amount), 0) AS proforma_amount
        FROM clients c
        JOIN brands b ON b.client_id = c.id
        JOIN stores s ON s.brand_id = b.id
        JOIN audits a ON a.store_id = s.id
        LEFT JOIN proforma_invoices pi ON a.proforma_id = pi.id
        """
            + (hasDates
                ? " WHERE (a.scheduled_date BETWEEN :from AND :to OR (a.scheduled_date IS NULL AND pi.creation_date BETWEEN :from AND :to))"
                : "")
            + """
        GROUP BY c.id, c.name
        ORDER BY COUNT(a.id) DESC
        LIMIT 8
        """;

    Query query = em.createNativeQuery(sql);
    if (hasDates) {
      query.setParameter("from", from);
      query.setParameter("to", to);
    }

    List<Object[]> rows = query.getResultList();
    List<BusinessHeadClientMetricDto> result = new ArrayList<>();

    for (Object[] row : rows) {
      Long id = toLongObj(row[0]);
      String name = (String) row[1];
      long total = toLong(row[2]);
      long completed = toLong(row[3]);
      long active = toLong(row[4]);
      long pending = toLong(row[5]);
      long amount = toLong(row[6]);

      result.add(new BusinessHeadClientMetricDto(id, name, total, completed, active, pending, amount));
    }

    return result;
  }

  @SuppressWarnings("unchecked")
  private List<CityDistributionDto> getCityDistribution(LocalDate from, LocalDate to) {
    boolean hasDates = from != null && to != null;

    String sql =
        """
        SELECT
          ci.id,
          ci.name,
          COUNT(a.id) AS total_audits,
          COUNT(a.id) FILTER (WHERE a.completed_id IS NOT NULL) AS completed_audits
        FROM cities ci
        JOIN stores s ON s.city_id = ci.id
        JOIN audits a ON a.store_id = s.id
        """
            + (hasDates
                ? " LEFT JOIN proforma_invoices pi ON a.proforma_id = pi.id WHERE (a.scheduled_date BETWEEN :from AND :to OR (a.scheduled_date IS NULL AND pi.creation_date BETWEEN :from AND :to))"
                : "")
            + """
        GROUP BY ci.id, ci.name
        ORDER BY COUNT(a.id) DESC
        LIMIT 8
        """;

    Query query = em.createNativeQuery(sql);
    if (hasDates) {
      query.setParameter("from", from);
      query.setParameter("to", to);
    }

    List<Object[]> rows = query.getResultList();
    List<CityDistributionDto> result = new ArrayList<>();

    for (Object[] row : rows) {
      Long id = toLongObj(row[0]);
      String name = (String) row[1];
      long total = toLong(row[2]);
      long completed = toLong(row[3]);

      result.add(new CityDistributionDto(id, name, total, completed));
    }

    return result;
  }

  private long toLong(Object obj) {
    if (obj instanceof Number num) {
      return num.longValue();
    }
    return 0L;
  }

  private Long toLongObj(Object obj) {
    if (obj instanceof Number num) {
      return num.longValue();
    }
    return null;
  }

  private Boolean toBoolean(Object obj) {
    if (obj instanceof Boolean b) {
      return b;
    }
    if (obj instanceof Number num) {
      return num.intValue() == 1;
    }
    return Boolean.FALSE;
  }
}
