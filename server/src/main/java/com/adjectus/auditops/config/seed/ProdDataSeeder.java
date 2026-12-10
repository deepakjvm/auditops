package com.adjectus.auditops.config.seed;

import com.adjectus.auditops.audit.AssignedAgent;
import com.adjectus.auditops.audit.AssignedAgentRepository;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedFreelancer;
import com.adjectus.auditops.audit.AssignedFreelancerRepository;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditPostCompletionChange;
import com.adjectus.auditops.audit.AuditPostCompletionChangeRepository;
import com.adjectus.auditops.audit.AuditQcMedia;
import com.adjectus.auditops.audit.AuditQcMediaRepository;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.AuditRescheduling;
import com.adjectus.auditops.audit.AuditReschedulingRepository;
import com.adjectus.auditops.audit.AuditSelfie;
import com.adjectus.auditops.audit.AuditSelfieRepository;
import com.adjectus.auditops.audit.AuditUnassignedAuditor;
import com.adjectus.auditops.audit.AuditUnassignedAuditorRepository;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.CancelledRepository;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.audit.CompletedRepository;
import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.InvitationToken;
import com.adjectus.auditops.auth.InvitationTokenRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.brand.Commercial;
import com.adjectus.auditops.brand.CommercialRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.oyo.address.Address;
import com.adjectus.auditops.oyo.address.AddressRepository;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.oyo.hotel.HotelRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.ProformaRepository;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.StockistType;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@Profile("prod")
@RequiredArgsConstructor
public class ProdDataSeeder implements CommandLineRunner {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final CityRepository cityRepo;
  private final BusinessHeadRepository businessHeadRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final InternalAuditorRepository internalAuditorRepo;
  private final VendorRepository vendorRepo;
  private final VariableRepository variableRepo;
  private final FreelancerRepository freelancerRepo;
  private final ClientRepository clientRepo;
  private final BrandRepository brandRepo;
  private final CommercialRepository commercialRepo;
  private final ProformaRepository proformaRepo;
  private final AddressRepository addressRepo;
  private final HotelRepository hotelRepo;
  private final StoreRepository storeRepo;
  private final CompletedRepository completedRepo;
  private final CancelledRepository cancelledRepo;
  private final AuditRepository auditRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedAgentRepository assignedAgentRepo;
  private final AssignedFreelancerRepository assignedFreelancerRepo;
  private final AuditQcMediaRepository auditQcMediaRepo;
  private final AuditSelfieRepository auditSelfieRepo;
  private final AuditReschedulingRepository auditReschedulingRepo;
  private final AuditPostCompletionChangeRepository auditPostCompletionChangeRepo;
  private final AuditUnassignedAuditorRepository auditUnassignedAuditorRepo;
  private final InvitationTokenRepository invitationTokenRepo;

  @Transactional
  @Override
  public void run(String... args) {
    if (auditRepo.count() > 0
        || businessHeadRepo.count() > 0
        || proformaRepo.count() > 0
        || storeRepo.count() > 0
        || addressRepo.count() > 0) {
      log.info("Database already populated; skipping ProdDataSeeder.");
      return;
    }

    log.info("Seeding database from data/seed-data.json.");
    SeedPayload data = loadPayload();

    Map<Long, City> cities = seedCities(data.cities());
    Map<Long, BusinessHead> bhs =
        saveAndMap(data.businessHeads(), BusinessHeadRow::id, this::toBh, businessHeadRepo);
    Map<Long, ProjectManager> pms =
        saveAndMap(data.projectManagers(), ProjectManagerRow::id, this::toPm, projectMgrRepo);
    Map<Long, InternalAuditor> ias =
        saveAndMap(data.internalAuditors(), InternalAuditorRow::id, this::toIa, internalAuditorRepo);
    Map<Long, Vendor> vendors =
        saveAndMap(data.vendors(), VendorRow::id, this::toVendor, vendorRepo);
    Map<Long, Variable> vars =
        saveAndMap(
            data.variables(),
            VariableRow::id,
            r -> toVariable(r, vendors),
            variableRepo);
    Map<Long, Freelancer> freelancers =
        saveAndMap(data.freelancers(), FreelancerRow::id, this::toFreelancer, freelancerRepo);
    Map<Long, Client> clients =
        saveAndMap(
            data.clients(),
            ClientRow::id,
            r -> toClient(r, pms, bhs),
            clientRepo);
    Map<Long, Brand> brands =
        saveAndMap(
            data.brands(),
            BrandRow::id,
            r -> toBrand(r, clients),
            brandRepo);
    Map<Long, Commercial> commercials =
        saveAndMap(
            data.commercials(),
            CommercialRow::id,
            r -> toCommercial(r, brands, pms, bhs),
            commercialRepo);
    linkBrandCommercials(data.brands(), brands, commercials);

    Map<Long, ProformaInvoice> proformas =
        saveAndMap(
            data.proformaInvoices(),
            ProformaRow::id,
            r -> toProforma(r, pms),
            proformaRepo);
    invitationTokenRepo.saveAll(data.invitationTokens().stream().map(this::toToken).toList());

    Map<Long, Address> addresses =
        saveAndMap(
            data.addresses(),
            AddressRow::id,
            r -> toAddress(r, cities),
            addressRepo);
    Map<Long, Hotel> hotels =
        saveAndMap(
            data.hotels(),
            HotelRow::id,
            r -> toHotel(r, addresses),
            hotelRepo);
    Map<Long, Store> stores =
        saveAndMap(
            data.stores(),
            StoreRow::id,
            r -> toStore(r, brands, cities),
            storeRepo);
    Map<Long, Completed> completeds =
        saveAndMap(
            data.completeds(),
            CompletedRow::id,
            r -> toCompleted(r, pms),
            completedRepo);
    Map<Long, Cancelled> cancelleds =
        saveAndMap(data.cancelleds(), CancelledRow::id, this::toCancelled, cancelledRepo);
    Map<Long, Audit> audits =
        saveAndMap(
            data.audits(),
            AuditRow::id,
            r -> toAudit(r, stores, hotels, proformas, completeds, cancelleds),
            auditRepo);

    if (data.assignedEmployees() != null) {
      assignedEmpRepo.saveAll(
          data.assignedEmployees().stream().map(r -> toAssignedEmp(r, audits, ias)).toList());
    }
    if (data.assignedAgents() != null) {
      assignedAgentRepo.saveAll(
          data.assignedAgents().stream().map(r -> toAssignedAgent(r, audits, vars)).toList());
    }
    if (data.assignedFreelancers() != null) {
      assignedFreelancerRepo.saveAll(
          data.assignedFreelancers().stream()
              .map(r -> toAssignedFl(r, audits, freelancers))
              .toList());
    }
    if (data.auditReschedulings() != null) {
      auditReschedulingRepo.saveAll(
          data.auditReschedulings().stream().map(r -> toRescheduling(r, audits)).toList());
    }
    if (data.auditPostCompletionChanges() != null) {
      auditPostCompletionChangeRepo.saveAll(
          data.auditPostCompletionChanges().stream().map(r -> toPostChange(r, audits)).toList());
    }
    if (data.auditUnassignedAuditors() != null) {
      auditUnassignedAuditorRepo.saveAll(
          data.auditUnassignedAuditors().stream()
              .map(r -> toUnassigned(r, audits, ias))
              .toList());
    }
    if (data.auditQcMedia() != null) {
      auditQcMediaRepo.saveAll(
          data.auditQcMedia().stream().map(r -> toQcMedia(r, audits, ias, vars, pms)).toList());
    }
    if (data.auditSelfies() != null) {
      auditSelfieRepo.saveAll(
          data.auditSelfies().stream().map(r -> toSelfie(r, audits, ias, vars, pms)).toList());
    }

    log.info(
        "ProdDataSeeder finished: {} audits, {} stores, {} hotels, {} proformas.",
        audits.size(),
        stores.size(),
        hotels.size(),
        proformas.size());
  }

  private SeedPayload loadPayload() {
    try (InputStream is = new ClassPathResource("data/seed-data.json").getInputStream()) {
      return MAPPER.readValue(is, SeedPayload.class);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to read data/seed-data.json", e);
    }
  }

  private Map<Long, City> seedCities(List<CityRow> cityRows) {
    cityRepo.deleteAllInBatch();
    return saveAndMap(cityRows, CityRow::id, this::toCity, cityRepo);
  }

  private City toCity(CityRow r) {
    City c = new City();
    c.setName(r.name());
    c.setState(r.state());
    c.setZone(r.zone());
    c.setIsMetro(r.isMetro());
    c.setIsState(r.isState());
    return c;
  }

  private <R, E> Map<Long, E> saveAndMap(
      List<R> rows,
      Function<R, Long> idExtractor,
      Function<R, E> mapper,
      JpaRepository<E, Long> repo) {
    Map<Long, E> result = new HashMap<>();
    List<E> entities = rows.stream().map(mapper).toList();
    List<E> saved = repo.saveAll(entities);
    for (int i = 0; i < saved.size(); i++) {
      result.put(idExtractor.apply(rows.get(i)), saved.get(i));
    }
    return result;
  }

  private void linkBrandCommercials(
      List<BrandRow> brandRows, Map<Long, Brand> brands, Map<Long, Commercial> commercials) {
    List<Brand> toUpdate = new ArrayList<>();
    for (BrandRow row : brandRows) {
      if (row.currentCommercialId() != null) {
        Brand brand = brands.get(row.id());
        Commercial commercial = commercials.get(row.currentCommercialId());
        brand.setCurrentCommercial(commercial);
        toUpdate.add(brand);
      }
    }
    if (!toUpdate.isEmpty()) {
      brandRepo.saveAll(toUpdate);
    }
  }

  private BusinessHead toBh(BusinessHeadRow r) {
    BusinessHead bh = new BusinessHead();
    bh.setName(r.name());
    bh.setEmployeeCode(r.employeeCode());
    bh.setPhoneNum(r.phoneNum());
    bh.setEmail(r.email());
    bh.setPassword(r.password());
    bh.setAvatar(r.avatar());
    return bh;
  }

  private ProjectManager toPm(ProjectManagerRow r) {
    ProjectManager pm = new ProjectManager();
    pm.setName(r.name());
    pm.setEmployeeCode(r.employeeCode());
    pm.setPhoneNum(r.phoneNum());
    pm.setEmail(r.email());
    pm.setPassword(r.password());
    pm.setAvatar(r.avatar());
    pm.setActive(r.active());
    pm.setIsOyo(r.isOyo());
    return pm;
  }

  private InternalAuditor toIa(InternalAuditorRow r) {
    InternalAuditor ia = new InternalAuditor();
    ia.setName(r.name());
    ia.setEmployeeCode(r.employeeCode());
    ia.setPhoneNum(r.phoneNum());
    ia.setEmail(r.email());
    ia.setPassword(r.password());
    ia.setAvatar(r.avatar());
    ia.setLocation(r.location());
    ia.setVehicle(r.vehicle());
    ia.setActive(r.active());
    ia.setIsOyo(r.isOyo());
    ia.setIsProjectManager(r.isProjectManager());
    return ia;
  }

  private Vendor toVendor(VendorRow r) {
    Vendor v = new Vendor();
    v.setName(r.name());
    v.setPhoneNum(r.phoneNum());
    v.setAgreementUrl(r.agreementUrl());
    v.setCommercialUrl(r.commercialUrl());
    v.setDayFee(r.dayFee());
    v.setNightFee(r.nightFee());
    v.setFee(r.fee());
    v.setActive(r.active());
    v.setIsOyo(r.isOyo());
    v.setCreatedAt(r.createdAt());
    v.setCreatedByName(r.createdByName());
    v.setCreatedByEmail(r.createdByEmail());
    return v;
  }

  private Variable toVariable(VariableRow r, Map<Long, Vendor> vendors) {
    Variable v = new Variable();
    v.setVendor(vendors.get(r.vendorId()));
    v.setName(r.name());
    v.setPhoneNum(r.phoneNum());
    v.setEmail(r.email());
    v.setPassword(r.password());
    v.setAvatar(r.avatar());
    v.setLocation(r.location());
    return v;
  }

  private Freelancer toFreelancer(FreelancerRow r) {
    Freelancer fl = new Freelancer();
    fl.setName(r.name());
    fl.setPhoneNum(r.phoneNum());
    fl.setEmail(r.email());
    fl.setAvatar(r.avatar());
    fl.setLocation(r.location());
    fl.setFee(r.fee());
    fl.setActive(r.active());
    fl.setIsOyo(r.isOyo());
    fl.setCreatedAt(r.createdAt());
    fl.setCreatedByName(r.createdByName());
    fl.setCreatedByEmail(r.createdByEmail());
    return fl;
  }

  private Client toClient(
      ClientRow r, Map<Long, ProjectManager> pms, Map<Long, BusinessHead> bhs) {
    Client c = new Client();
    c.setName(r.name());
    c.setRegionalBizMgr(r.regionalBizMgr());
    c.setRbmNum(r.rbmNum());
    c.setCreatedByPm(r.createdByPmId() != null ? pms.get(r.createdByPmId()) : null);
    c.setCreatedByBh(r.createdByBhId() != null ? bhs.get(r.createdByBhId()) : null);
    c.setActive(r.active());
    return c;
  }

  private Brand toBrand(BrandRow r, Map<Long, Client> clients) {
    Brand b = new Brand();
    b.setName(r.name());
    b.setClient(clients.get(r.clientId()));
    return b;
  }

  private Commercial toCommercial(
      CommercialRow r,
      Map<Long, Brand> brands,
      Map<Long, ProjectManager> pms,
      Map<Long, BusinessHead> bhs) {
    Commercial c = new Commercial();
    c.setBrand(brands.get(r.brandId()));
    c.setCommercialAgreementUrl(r.commercialAgreementUrl());
    c.setCommercialNo(r.commercialNo());
    c.setCommercialType(r.commercialType());
    c.setFixedPrice(r.fixedPrice());
    c.setPerPieceMetro(r.perPieceMetro());
    c.setPerPieceNonMetro(r.perPieceNonMetro());
    c.setStockThreshold(r.stockThreshold());
    c.setPerAuditorPrice(r.perAuditorPrice());
    c.setCommercialSlabs(r.commercialSlabs());
    c.setCreatedByPm(r.createdByPmId() != null ? pms.get(r.createdByPmId()) : null);
    c.setCreatedByBh(r.createdByBhId() != null ? bhs.get(r.createdByBhId()) : null);
    c.setCommercialCreatedAt(r.commercialCreatedAt());
    return c;
  }

  private ProformaInvoice toProforma(ProformaRow r, Map<Long, ProjectManager> pms) {
    ProformaInvoice pi = new ProformaInvoice();
    pi.setProjectManager(pms.get(r.projectManagerId()));
    pi.setNumber(r.number());
    pi.setAmount(r.amount());
    pi.setGst(r.gst());
    pi.setCreationDate(r.creationDate());
    pi.setPurchaseOrderDocumentUrl(r.purchaseOrderDocumentUrl());
    pi.setInvoiceDocumentUrl(r.invoiceDocumentUrl());
    return pi;
  }

  private InvitationToken toToken(TokenRow r) {
    InvitationToken it = new InvitationToken();
    it.setToken(r.token());
    it.setEmail(r.email());
    it.setRole(r.role());
    it.setType(r.type());
    it.setExpiryDate(r.expiryDate());
    it.setUsed(r.used());
    it.setCreatedAt(r.createdAt());
    it.setUsedAt(r.usedAt());
    return it;
  }

  private Address toAddress(AddressRow r, Map<Long, City> cities) {
    Address a = new Address();
    a.setCity(r.cityId() != null ? cities.get(r.cityId()) : null);
    a.setCluster(r.cluster());
    a.setHub(r.hub());
    a.setLandmark(r.landmark());
    a.setFullAddress(r.fullAddress());
    a.setPin(r.pin());
    a.setMapLink(r.mapLink());
    return a;
  }

  private Hotel toHotel(HotelRow r, Map<Long, Address> addresses) {
    Hotel h = new Hotel();
    h.setCode(r.code());
    h.setOyoName(r.oyoName());
    h.setName(r.name());
    h.setOperator(r.operator());
    h.setRoomCnt(r.roomCnt());
    h.setPhone(r.phone());
    h.setNote(r.note());
    h.setCreatedAt(r.createdAt());
    h.setExternalAccessToken(r.externalAccessToken());
    h.setAddress(r.addressId() != null ? addresses.get(r.addressId()) : null);
    return h;
  }

  private Store toStore(StoreRow r, Map<Long, Brand> brands, Map<Long, City> cities) {
    Store s = new Store();
    s.setBrand(r.brandId() != null ? brands.get(r.brandId()) : null);
    s.setCity(r.cityId() != null ? cities.get(r.cityId()) : null);
    s.setName(r.name());
    s.setCode(r.code());
    s.setPhoneNum(r.phoneNum());
    s.setEmail(r.email());
    s.setStockistType(r.stockistType());
    s.setAddress(r.address());
    s.setShift(r.shift());
    s.setStoreType(r.storeType());
    return s;
  }

  private Completed toCompleted(CompletedRow r, Map<Long, ProjectManager> pms) {
    Completed c = new Completed();
    c.setDate(r.date());
    c.setNotes(r.notes());
    c.setSignOffCopyUrl(r.signOffCopyUrl());
    c.setVarianceReportUrl(r.varianceReportUrl());
    c.setStatus(r.status());
    c.setSubmittedAt(r.submittedAt());
    c.setApprovedAt(r.approvedAt());
    c.setApprovedById(remapPmId(r.approvedById(), pms));
    c.setApprovedByEmail(r.approvedByEmail());
    c.setApprovedByName(r.approvedByName());
    c.setRejectionReason(r.rejectionReason());
    c.setRejectedAt(r.rejectedAt());
    c.setRejectedById(remapPmId(r.rejectedById(), pms));
    c.setRejectedByEmail(r.rejectedByEmail());
    c.setRejectedByName(r.rejectedByName());
    c.setVarianceReportUploadedByAuditor(r.varianceReportUploadedByAuditor());
    c.setSignOffCopyUploadedByAuditor(r.signOffCopyUploadedByAuditor());
    c.setVarianceReportUploadedAt(r.varianceReportUploadedAt());
    c.setSignOffCopyUploadedAt(r.signOffCopyUploadedAt());
    c.setPhysicalStockQty(r.physicalStockQty());
    c.setPhysicalStockValue(r.physicalStockValue());
    c.setStoragePurged(r.storagePurged());
    c.setPurgedAt(r.purgedAt());
    return c;
  }

  private Cancelled toCancelled(CancelledRow r) {
    Cancelled c = new Cancelled();
    c.setDate(r.date());
    c.setReason(r.reason());
    return c;
  }

  private Audit toAudit(
      AuditRow r,
      Map<Long, Store> stores,
      Map<Long, Hotel> hotels,
      Map<Long, ProformaInvoice> proformas,
      Map<Long, Completed> completeds,
      Map<Long, Cancelled> cancelleds) {
    Audit a = new Audit();
    a.setStore(r.storeId() != null ? stores.get(r.storeId()) : null);
    a.setHotel(r.hotelId() != null ? hotels.get(r.hotelId()) : null);
    a.setProforma(r.proformaId() != null ? proformas.get(r.proformaId()) : null);
    a.setCompleted(r.completedId() != null ? completeds.get(r.completedId()) : null);
    a.setCancelled(r.cancelledId() != null ? cancelleds.get(r.cancelledId()) : null);
    a.setStockQty(r.stockQty());
    a.setStockValue(r.stockValue());
    a.setPhysicalStockQty(r.physicalStockQty());
    a.setPhysicalStockValue(r.physicalStockValue());
    a.setNote(r.note());
    a.setAuditDate(r.auditDate());
    a.setTimeFrom(r.timeFrom());
    a.setTimeTo(r.timeTo());
    a.setAssignedAt(r.assignedAt());
    a.setCreatedAt(r.createdAt());
    a.setExternalAccessToken(r.externalAccessToken());
    return a;
  }

  private AssignedEmployee toAssignedEmp(
      AssignedEmpRow r, Map<Long, Audit> audits, Map<Long, InternalAuditor> ias) {
    AssignedEmployee ae = new AssignedEmployee();
    ae.setAudit(audits.get(r.auditId()));
    ae.setEmployee(ias.get(r.internalAuditorId()));
    ae.setReachedSelfieUrl(r.reachedSelfieUrl());
    ae.setReachedAt(r.reachedAt());
    ae.setLeavingSelfieUrl(r.leavingSelfieUrl());
    ae.setLeavingAt(r.leavingAt());
    return ae;
  }

  private AssignedAgent toAssignedAgent(
      AssignedAgentRow r, Map<Long, Audit> audits, Map<Long, Variable> vars) {
    AssignedAgent aa = new AssignedAgent();
    aa.setAudit(audits.get(r.auditId()));
    aa.setVariable(vars.get(r.variableId()));
    aa.setReachedSelfieUrl(r.reachedSelfieUrl());
    aa.setReachedAt(r.reachedAt());
    aa.setLeavingSelfieUrl(r.leavingSelfieUrl());
    aa.setLeavingAt(r.leavingAt());
    return aa;
  }

  private AssignedFreelancer toAssignedFl(
      AssignedFlRow r, Map<Long, Audit> audits, Map<Long, Freelancer> freelancers) {
    AssignedFreelancer af = new AssignedFreelancer();
    af.setAudit(audits.get(r.auditId()));
    af.setFreelancer(freelancers.get(r.freelancerId()));
    af.setReachedSelfieUrl(r.reachedSelfieUrl());
    af.setReachedAt(r.reachedAt());
    af.setLeavingSelfieUrl(r.leavingSelfieUrl());
    af.setLeavingAt(r.leavingAt());
    af.setFee(r.fee());
    return af;
  }

  private AuditRescheduling toRescheduling(ReschedulingRow r, Map<Long, Audit> audits) {
    AuditRescheduling ar = new AuditRescheduling();
    ar.setAudit(audits.get(r.auditId()));
    ar.setPreviousDate(r.previousDate());
    ar.setNewDate(r.newDate());
    ar.setReason(r.reason());
    ar.setRescheduledByName(r.rescheduledByName());
    ar.setRescheduledByEmail(r.rescheduledByEmail());
    ar.setRescheduledAt(r.rescheduledAt());
    return ar;
  }

  private AuditPostCompletionChange toPostChange(PostChangeRow r, Map<Long, Audit> audits) {
    AuditPostCompletionChange ch = new AuditPostCompletionChange();
    ch.setAudit(audits.get(r.auditId()));
    ch.setUpdatedByName(r.updatedByName());
    ch.setUpdatedByEmail(r.updatedByEmail());
    ch.setUpdateNote(r.updateNote());
    ch.setChangedAt(r.changedAt());
    ch.setOldValuesJson(r.oldValuesJson());
    ch.setNewValuesJson(r.newValuesJson());
    ch.setChangedFieldsSummary(r.changedFieldsSummary());
    return ch;
  }

  private AuditUnassignedAuditor toUnassigned(
      UnassignedRow r, Map<Long, Audit> audits, Map<Long, InternalAuditor> ias) {
    AuditUnassignedAuditor ua = new AuditUnassignedAuditor();
    ua.setAudit(audits.get(r.auditId()));
    ua.setEmployee(ias.get(r.internalAuditorId()));
    ua.setUnassignedAt(r.unassignedAt());
    ua.setUnassignedByName(r.unassignedByName());
    ua.setUnassignedByEmail(r.unassignedByEmail());
    return ua;
  }

  private AuditQcMedia toQcMedia(
      QcMediaRow r,
      Map<Long, Audit> audits,
      Map<Long, InternalAuditor> ias,
      Map<Long, Variable> vars,
      Map<Long, ProjectManager> pms) {
    AuditQcMedia m = new AuditQcMedia();
    m.setAudit(audits.get(r.auditId()));
    m.setMediaType(r.mediaType());
    m.setMediaUrl(r.mediaUrl());
    m.setOriginalFilename(r.originalFilename());
    m.setFileSizeBytes(r.fileSizeBytes());
    m.setDurationSeconds(r.durationSeconds());
    m.setUploaderType(r.uploaderType());
    m.setUploaderId(remapUploaderId(r.uploaderType(), r.uploaderId(), ias, vars, pms));
    m.setUploaderName(r.uploaderName());
    m.setUploaderEmail(r.uploaderEmail());
    m.setStoragePurged(r.storagePurged());
    m.setPurgedAt(r.purgedAt());
    m.setCreatedAt(r.createdAt());
    return m;
  }

  private AuditSelfie toSelfie(
      SelfieRow r,
      Map<Long, Audit> audits,
      Map<Long, InternalAuditor> ias,
      Map<Long, Variable> vars,
      Map<Long, ProjectManager> pms) {
    AuditSelfie s = new AuditSelfie();
    s.setAudit(audits.get(r.auditId()));
    s.setType(r.type());
    s.setSelfieUrl(r.selfieUrl());
    s.setUploaderType(r.uploaderType());
    s.setUploaderId(remapUploaderId(r.uploaderType(), r.uploaderId(), ias, vars, pms));
    s.setUploaderName(r.uploaderName());
    s.setUploaderEmail(r.uploaderEmail());
    s.setStoragePurged(r.storagePurged());
    s.setPurgedAt(r.purgedAt());
    s.setCreatedAt(r.createdAt());
    return s;
  }

  private static Long remapPmId(Long rdsPmId, Map<Long, ProjectManager> pms) {
    if (rdsPmId == null) {
      return null;
    }
    ProjectManager pm = pms.get(rdsPmId);
    return pm != null ? pm.getId() : rdsPmId;
  }

  private static Long remapUploaderId(
      String uploaderType,
      Long rdsUploaderId,
      Map<Long, InternalAuditor> ias,
      Map<Long, Variable> vars,
      Map<Long, ProjectManager> pms) {
    if (rdsUploaderId == null || rdsUploaderId == 0L || "EXTERNAL".equalsIgnoreCase(uploaderType)) {
      return 0L;
    }
    if ("VARIABLE".equalsIgnoreCase(uploaderType)) {
      Variable v = vars.get(rdsUploaderId);
      return v != null ? v.getId() : rdsUploaderId;
    }
    InternalAuditor ia = ias.get(rdsUploaderId);
    if (ia != null) {
      return ia.getId();
    }
    ProjectManager pm = pms.get(rdsUploaderId);
    return pm != null ? pm.getId() : rdsUploaderId;
  }

  private record SeedPayload(
      List<CityRow> cities,
      List<BusinessHeadRow> businessHeads,
      List<ProjectManagerRow> projectManagers,
      List<InternalAuditorRow> internalAuditors,
      List<VendorRow> vendors,
      List<VariableRow> variables,
      List<FreelancerRow> freelancers,
      List<ClientRow> clients,
      List<BrandRow> brands,
      List<CommercialRow> commercials,
      List<ProformaRow> proformaInvoices,
      List<TokenRow> invitationTokens,
      List<AddressRow> addresses,
      List<HotelRow> hotels,
      List<StoreRow> stores,
      List<CompletedRow> completeds,
      List<CancelledRow> cancelleds,
      List<AuditRow> audits,
      List<AssignedEmpRow> assignedEmployees,
      List<AssignedAgentRow> assignedAgents,
      List<AssignedFlRow> assignedFreelancers,
      List<ReschedulingRow> auditReschedulings,
      List<PostChangeRow> auditPostCompletionChanges,
      List<UnassignedRow> auditUnassignedAuditors,
      List<QcMediaRow> auditQcMedia,
      List<SelfieRow> auditSelfies) {}

  private record CityRow(
      Long id, String name, String state, String zone, Boolean isMetro, Boolean isState) {}

  private record BusinessHeadRow(
      Long id,
      String name,
      String employeeCode,
      String phoneNum,
      String email,
      String password,
      String avatar) {}

  private record ProjectManagerRow(
      Long id,
      String name,
      String employeeCode,
      String phoneNum,
      String email,
      String password,
      String avatar,
      Boolean active,
      Boolean isOyo) {}

  private record InternalAuditorRow(
      Long id,
      String name,
      String employeeCode,
      String phoneNum,
      String email,
      String password,
      String avatar,
      String location,
      String vehicle,
      Boolean active,
      Boolean isOyo,
      Boolean isProjectManager) {}

  private record VendorRow(
      Long id,
      String name,
      String phoneNum,
      String agreementUrl,
      String commercialUrl,
      Integer dayFee,
      Integer nightFee,
      Integer fee,
      Boolean active,
      Boolean isOyo,
      LocalDateTime createdAt,
      String createdByName,
      String createdByEmail) {}

  private record VariableRow(
      Long id,
      Long vendorId,
      String name,
      String phoneNum,
      String email,
      String password,
      String avatar,
      String location) {}

  private record FreelancerRow(
      Long id,
      String name,
      String phoneNum,
      String email,
      String avatar,
      String location,
      Integer fee,
      Boolean active,
      Boolean isOyo,
      LocalDateTime createdAt,
      String createdByName,
      String createdByEmail) {}

  private record ClientRow(
      Long id,
      String name,
      String regionalBizMgr,
      String rbmNum,
      Long createdByPmId,
      Long createdByBhId,
      Boolean active) {}

  private record BrandRow(Long id, String name, Long clientId, Long currentCommercialId) {}

  private record CommercialRow(
      Long id,
      Long brandId,
      String commercialAgreementUrl,
      String commercialNo,
      String commercialType,
      Double fixedPrice,
      Double perPieceMetro,
      Double perPieceNonMetro,
      Integer stockThreshold,
      Double perAuditorPrice,
      String commercialSlabs,
      Long createdByPmId,
      Long createdByBhId,
      LocalDateTime commercialCreatedAt) {}

  private record ProformaRow(
      Long id,
      Long projectManagerId,
      String number,
      Integer amount,
      Integer gst,
      LocalDate creationDate,
      String purchaseOrderDocumentUrl,
      String invoiceDocumentUrl) {}

  private record TokenRow(
      Long id,
      String token,
      String email,
      String role,
      String type,
      LocalDateTime expiryDate,
      Boolean used,
      LocalDateTime createdAt,
      LocalDateTime usedAt) {}

  private record AddressRow(
      Long id,
      Long cityId,
      String cluster,
      String hub,
      String landmark,
      String fullAddress,
      String pin,
      String mapLink) {}

  private record HotelRow(
      Long id,
      String code,
      String oyoName,
      String name,
      String operator,
      Integer roomCnt,
      String phone,
      String note,
      LocalDate createdAt,
      String externalAccessToken,
      Long addressId) {}

  private record StoreRow(
      Long id,
      Long brandId,
      Long cityId,
      String name,
      String code,
      String phoneNum,
      String email,
      StockistType stockistType,
      String address,
      Shift shift,
      StoreType storeType) {}

  private record CompletedRow(
      Long id,
      LocalDate date,
      String notes,
      String signOffCopyUrl,
      String varianceReportUrl,
      String status,
      LocalDateTime submittedAt,
      LocalDateTime approvedAt,
      Long approvedById,
      String approvedByEmail,
      String approvedByName,
      String rejectionReason,
      LocalDateTime rejectedAt,
      Long rejectedById,
      String rejectedByEmail,
      String rejectedByName,
      Boolean varianceReportUploadedByAuditor,
      Boolean signOffCopyUploadedByAuditor,
      LocalDateTime varianceReportUploadedAt,
      LocalDateTime signOffCopyUploadedAt,
      Integer physicalStockQty,
      Double physicalStockValue,
      Boolean storagePurged,
      LocalDateTime purgedAt) {}

  private record CancelledRow(Long id, LocalDate date, String reason) {}

  private record AuditRow(
      Long id,
      Long storeId,
      Long hotelId,
      Long proformaId,
      Long completedId,
      Long cancelledId,
      Integer stockQty,
      Integer stockValue,
      Integer physicalStockQty,
      Double physicalStockValue,
      String note,
      LocalDate auditDate,
      LocalTime timeFrom,
      LocalTime timeTo,
      LocalDateTime assignedAt,
      LocalDate createdAt,
      String externalAccessToken) {}

  private record AssignedEmpRow(
      Long id,
      Long auditId,
      Long internalAuditorId,
      String reachedSelfieUrl,
      LocalDateTime reachedAt,
      String leavingSelfieUrl,
      LocalDateTime leavingAt) {}

  private record AssignedAgentRow(
      Long id,
      Long auditId,
      Long variableId,
      String reachedSelfieUrl,
      LocalDateTime reachedAt,
      String leavingSelfieUrl,
      LocalDateTime leavingAt) {}

  private record AssignedFlRow(
      Long id,
      Long auditId,
      Long freelancerId,
      String reachedSelfieUrl,
      LocalDateTime reachedAt,
      String leavingSelfieUrl,
      LocalDateTime leavingAt,
      Integer fee) {}

  private record ReschedulingRow(
      Long id,
      Long auditId,
      LocalDate previousDate,
      LocalDate newDate,
      String reason,
      String rescheduledByName,
      String rescheduledByEmail,
      LocalDateTime rescheduledAt) {}

  private record PostChangeRow(
      Long id,
      Long auditId,
      String updatedByName,
      String updatedByEmail,
      String updateNote,
      LocalDateTime changedAt,
      String oldValuesJson,
      String newValuesJson,
      String changedFieldsSummary) {}

  private record UnassignedRow(
      Long id,
      Long auditId,
      Long internalAuditorId,
      LocalDateTime unassignedAt,
      String unassignedByName,
      String unassignedByEmail) {}

  private record QcMediaRow(
      Long id,
      Long auditId,
      String mediaType,
      String mediaUrl,
      String originalFilename,
      Long fileSizeBytes,
      Double durationSeconds,
      String uploaderType,
      Long uploaderId,
      String uploaderName,
      String uploaderEmail,
      Boolean storagePurged,
      LocalDateTime purgedAt,
      LocalDateTime createdAt) {}

  private record SelfieRow(
      Long id,
      Long auditId,
      String type,
      String selfieUrl,
      String uploaderType,
      Long uploaderId,
      String uploaderName,
      String uploaderEmail,
      Boolean storagePurged,
      LocalDateTime purgedAt,
      LocalDateTime createdAt) {}
}
