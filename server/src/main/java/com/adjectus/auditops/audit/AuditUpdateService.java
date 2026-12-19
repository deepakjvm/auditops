package com.adjectus.auditops.audit;

import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.city.CityRepository;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;
import com.adjectus.auditops.common.entity.Employee;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.freelancer.FreelancerRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.oyo.address.Address;
import com.adjectus.auditops.oyo.address.AddressRepository;
import com.adjectus.auditops.oyo.hotel.Hotel;
import com.adjectus.auditops.oyo.hotel.HotelRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.proforma.dto.AuditCellError;
import com.adjectus.auditops.proforma.dto.AuditsValidationResponse;
import com.adjectus.auditops.security.SecurityUtils;
import com.adjectus.auditops.store.Shift;
import com.adjectus.auditops.store.StockistType;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreRepository;
import com.adjectus.auditops.store.StoreService;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;
import com.adjectus.auditops.vendor.VendorRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Service
public class AuditUpdateService {

  private final AuditRepository auditRepo;
  private final StoreRepository storeRepo;
  private final HotelRepository hotelRepo;
  private final AddressRepository addressRepo;
  private final ClientRepository clientRepo;
  private final BrandRepository brandRepo;
  private final CityRepository cityRepo;
  private final InternalAuditorRepository internalAuditorRepo;
  private final VendorRepository vendorRepo;
  private final VariableRepository variableRepo;
  private final FreelancerRepository freelancerRepo;
  private final AuditReschedulingRepository auditReschedulingRepo;
  private final AuditPostCompletionChangeRepository postCompletionChangeRepo;
  private final AuditUnassignedAuditorRepository unassignedAuditorRepo;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedAgentRepository assignedAgentRepo;
  private final AssignedFreelancerRepository assignedFreelancerRepo;
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final DataFormatter dataFormatter = new DataFormatter();

  public AuditUpdateService(
      AuditRepository auditRepo,
      StoreRepository storeRepo,
      HotelRepository hotelRepo,
      AddressRepository addressRepo,
      ClientRepository clientRepo,
      BrandRepository brandRepo,
      CityRepository cityRepo,
      InternalAuditorRepository internalAuditorRepo,
      VendorRepository vendorRepo,
      VariableRepository variableRepo,
      FreelancerRepository freelancerRepo,
      AuditReschedulingRepository auditReschedulingRepo,
      AuditPostCompletionChangeRepository postCompletionChangeRepo,
      AuditUnassignedAuditorRepository unassignedAuditorRepo,
      AssignedEmpRepository assignedEmpRepo,
      AssignedAgentRepository assignedAgentRepo,
      AssignedFreelancerRepository assignedFreelancerRepo) {
    this.auditRepo = auditRepo;
    this.storeRepo = storeRepo;
    this.hotelRepo = hotelRepo;
    this.addressRepo = addressRepo;
    this.clientRepo = clientRepo;
    this.brandRepo = brandRepo;
    this.cityRepo = cityRepo;
    this.internalAuditorRepo = internalAuditorRepo;
    this.vendorRepo = vendorRepo;
    this.variableRepo = variableRepo;
    this.freelancerRepo = freelancerRepo;
    this.auditReschedulingRepo = auditReschedulingRepo;
    this.postCompletionChangeRepo = postCompletionChangeRepo;
    this.unassignedAuditorRepo = unassignedAuditorRepo;
    this.assignedEmpRepo = assignedEmpRepo;
    this.assignedAgentRepo = assignedAgentRepo;
    this.assignedFreelancerRepo = assignedFreelancerRepo;
  }

  public static final String[] UPDATE_HEADERS = {
    "Audit ID",
    "PI No.*",
    "PI Amount",
    "Party Code",
    "Party Name",
    "From Date*",
    "To Date*",
    "From Time*",
    "To Time*",
    "Shift*",
    "Brand*",
    "City*",
    "Metro/Non-Metro*",
    "GSTIN*",
    "Phone",
    "Email",
    "Address",
    "Type (Store, Distributor, Warehouse)*",
    "SOH",
    "Stock Value",
    "Sub/Super-stockist (Distributor)",
    "Internal Team",
    "Vendor",
    "Vendor Phone No.s",
    "Vendor Day Fee",
    "Vendor Night Fee",
    "Vendor Agents",
    "Vendor Agent Phone No.s",
    "Freelancers",
    "Freelancers Phone No.s",
    "Freelancers Fee",
    "Note",
    "Update note*"
  };

  public static final String[] OYO_UPDATE_HEADERS = {
    "Audit ID",
    "PI No.*",
    "PI Amount",
    "Code*",
    "Oyo Name*",
    "Hotel Name",
    "Operator",
    "Total Rooms",
    "City*",
    "Metro/Non-Metro*",
    "Cluster",
    "Hub*",
    "Landmark",
    "Address*",
    "PIN",
    "Map Link",
    "Phone",
    "Internal Auditor(s)",
    "Vendor(s)",
    "Vendor Phone(s)",
    "Vendor day fee",
    "Vendor night fee",
    "Vendor agent(s)",
    "Vendor agent phones",
    "Freelancer(s)",
    "Freelancer phones",
    "Freelancers fee",
    "Note",
    "Update note*"
  };

  /**
   * Generates a pre-filled Excel spreadsheet for the specified audits.
   */
  @Transactional(readOnly = true)
  public byte[] generateAuditsUpdateTemplate(List<Long> auditIds) throws IOException {
    return generateAuditsUpdateTemplate(auditIds, null);
  }

  /**
   * Generates a pre-filled Excel spreadsheet for the specified audits (standard or Oyo).
   */
  @Transactional(readOnly = true)
  public byte[] generateAuditsUpdateTemplate(List<Long> auditIds, Boolean isOyo) throws IOException {
    List<Audit> audits =
        auditIds != null && !auditIds.isEmpty()
            ? auditRepo.findAllById(auditIds)
            : Collections.emptyList();

    boolean oyo = Boolean.TRUE.equals(isOyo);
    if (!oyo && isOyo == null && !audits.isEmpty()) {
      oyo = audits.stream().anyMatch(a -> a.getHotel() != null);
    }

    Map<Long, List<AssignedEmployee>> empsByAuditId =
        audits.isEmpty()
            ? Map.of()
            : assignedEmpRepo.findByAuditIn(audits).stream()
                .filter(ae -> ae.getAudit() != null)
                .collect(Collectors.groupingBy(ae -> ae.getAudit().getId()));

    Map<Long, List<AssignedAgent>> varsByAuditId =
        audits.isEmpty()
            ? Map.of()
            : assignedAgentRepo.findByAuditIn(audits).stream()
                .filter(av -> av.getAudit() != null)
                .collect(Collectors.groupingBy(av -> av.getAudit().getId()));

    Map<Long, List<AssignedFreelancer>> freelancersByAuditId =
        audits.isEmpty()
            ? Map.of()
            : assignedFreelancerRepo.findByAuditIn(audits).stream()
                .filter(af -> af.getAudit() != null)
                .collect(Collectors.groupingBy(af -> af.getAudit().getId()));

    try (Workbook workbook = new XSSFWorkbook()) {
      Sheet sheet = workbook.createSheet("Audit Updates");
      Row headerRow = sheet.createRow(0);

      CellStyle headerStyle = workbook.createCellStyle();
      Font font = workbook.createFont();
      font.setBold(true);
      headerStyle.setFont(font);

      String[] headers = oyo ? OYO_UPDATE_HEADERS : UPDATE_HEADERS;
      for (int i = 0; i < headers.length; i++) {
        Cell cell = headerRow.createCell(i);
        cell.setCellValue(headers[i]);
        cell.setCellStyle(headerStyle);
      }

      int rowIndex = 1;
      for (Audit audit : audits) {
        Row row = sheet.createRow(rowIndex++);
        Store store = audit.getStore();
        Brand brand = store != null ? store.getBrand() : null;
        Client client = brand != null ? brand.getClient() : null;
        ProformaInvoice pi = audit.getProforma();

        List<AssignedEmployee> emps = empsByAuditId.getOrDefault(audit.getId(), Collections.emptyList());
        List<AssignedAgent> vars = varsByAuditId.getOrDefault(audit.getId(), Collections.emptyList());
        List<AssignedFreelancer> fls = freelancersByAuditId.getOrDefault(audit.getId(), Collections.emptyList());

        String internalTeam =
            emps.stream()
                .map(ae -> ae.getEmployee() != null ? ae.getEmployee().getName() : (ae.getInternalAuditor() != null ? ae.getInternalAuditor().getName() : ""))
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(", "));

        List<String> vendorNamesList = new ArrayList<>();
        List<String> vendorPhonesList = new ArrayList<>();
        List<String> vendorFeesList = new ArrayList<>();
        List<String> vendorDayFeesList = new ArrayList<>();
        List<String> vendorNightFeesList = new ArrayList<>();

        List<Vendor> vends =
            vars.stream()
                .map(AssignedAgent::getVariable)
                .filter(Objects::nonNull)
                .map(Variable::getVendor)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        if (!vends.isEmpty()) {
          for (Vendor v : vends) {
            if (v.getName() != null && !v.getName().isBlank()) {
              vendorNamesList.add(v.getName());
              vendorPhonesList.add(v.getPhoneNum() != null ? v.getPhoneNum() : "");
              Integer dayFee = v.getDayFee() != null ? v.getDayFee() : v.getFee();
              Integer nightFee = v.getNightFee();
              vendorDayFeesList.add(dayFee != null ? String.valueOf(dayFee) : "");
              vendorNightFeesList.add(nightFee != null ? String.valueOf(nightFee) : "");
              Integer fee = dayFee != null ? dayFee : v.getFee();
              vendorFeesList.add(fee != null ? String.valueOf(fee) : "");
            }
          }
        }

        List<String> agentNamesList = new ArrayList<>();
        List<String> agentPhonesList = new ArrayList<>();
        for (AssignedAgent avar : vars) {
          Variable v = avar.getVariable();
          if (v != null && v.getName() != null && !v.getName().isBlank()) {
            agentNamesList.add(v.getName());
            agentPhonesList.add(v.getPhoneNum() != null ? v.getPhoneNum() : "");
          }
        }

        List<String> flNamesList = new ArrayList<>();
        List<String> flPhonesList = new ArrayList<>();
        List<String> flFeesList = new ArrayList<>();
        for (AssignedFreelancer af : fls) {
          Freelancer f = af.getFreelancer();
          if (f != null && f.getName() != null && !f.getName().isBlank()) {
            flNamesList.add(f.getName());
            flPhonesList.add(f.getPhoneNum() != null ? f.getPhoneNum() : "");
            Integer fee = af.getFee() != null ? af.getFee() : f.getFee();
            flFeesList.add(fee != null ? String.valueOf(fee) : "");
          }
        }

        if (oyo) {
          Hotel hotel = audit.getHotel();
          Address addr = hotel != null ? hotel.getAddress() : null;
          // 0: Audit ID
          row.createCell(0).setCellValue(audit.getId());
          // 1: PI No.*
          row.createCell(1).setCellValue(pi != null && pi.getNumber() != null ? pi.getNumber() : "");
          // 2: PI Amount
          row.createCell(2).setCellValue(pi != null && pi.getAmount() != null ? String.valueOf(pi.getAmount()) : "");
          // 3: Code*
          row.createCell(3).setCellValue(hotel != null && hotel.getCode() != null ? hotel.getCode() : "");
          // 4: Oyo Name*
          row.createCell(4).setCellValue(hotel != null && hotel.getOyoName() != null ? hotel.getOyoName() : "");
          // 5: Hotel Name
          row.createCell(5).setCellValue(hotel != null && hotel.getName() != null ? hotel.getName() : "");
          // 6: Operator
          row.createCell(6).setCellValue(hotel != null && hotel.getOperator() != null ? hotel.getOperator() : "");
          // 7: Total Rooms
          row.createCell(7).setCellValue(hotel != null && hotel.getRoomCnt() != null ? String.valueOf(hotel.getRoomCnt()) : "");
          // 8: City*
          row.createCell(8).setCellValue(addr != null && addr.getCity() != null ? addr.getCity().getName() : "");
          // 9: Metro/Non-Metro*
          row.createCell(9).setCellValue(Audit.formatMetroLabel(audit.getIsMetro()));
          // 10: Cluster
          row.createCell(10).setCellValue(addr != null && addr.getCluster() != null ? addr.getCluster() : "");
          // 11: Hub*
          row.createCell(11).setCellValue(addr != null && addr.getHub() != null ? addr.getHub() : "");
          // 12: Landmark
          row.createCell(12).setCellValue(addr != null && addr.getLandmark() != null ? addr.getLandmark() : "");
          // 13: Address*
          row.createCell(13).setCellValue(addr != null && addr.getFullAddress() != null ? addr.getFullAddress() : "");
          // 14: PIN
          row.createCell(14).setCellValue(addr != null && addr.getPin() != null ? addr.getPin() : "");
          // 15: Map Link
          row.createCell(15).setCellValue(addr != null && addr.getMapLink() != null ? addr.getMapLink() : "");
          // 16: Phone
          row.createCell(16).setCellValue(hotel != null && hotel.getPhone() != null ? hotel.getPhone() : "");
          // 17: Internal Auditor(s)
          row.createCell(17).setCellValue(internalTeam);
          // 18: Vendor(s)
          row.createCell(18).setCellValue(String.join(", ", vendorNamesList));
          // 19: Vendor Phone(s)
          row.createCell(19).setCellValue(String.join(", ", vendorPhonesList));
          // 20: Vendor day fee
          row.createCell(20).setCellValue(String.join(", ", vendorDayFeesList));
          // 21: Vendor night fee
          row.createCell(21).setCellValue(String.join(", ", vendorNightFeesList));
          // 22: Vendor agent(s)
          row.createCell(22).setCellValue(String.join(", ", agentNamesList));
          // 23: Vendor agent phones
          row.createCell(23).setCellValue(String.join(", ", agentPhonesList));
          // 24: Freelancer(s)
          row.createCell(24).setCellValue(String.join(", ", flNamesList));
          // 25: Freelancer phones
          row.createCell(25).setCellValue(String.join(", ", flPhonesList));
          // 26: Freelancers fee
          row.createCell(26).setCellValue(String.join(", ", flFeesList));
          // 27: Note
          row.createCell(27).setCellValue(audit.getNote() != null ? audit.getNote() : "");
          // 28: Update note*
          row.createCell(28).setCellValue("");
        } else {
          // 0: Audit ID
          row.createCell(0).setCellValue(audit.getId());

          // 1: PI No.
          row.createCell(1).setCellValue(pi != null && pi.getNumber() != null ? pi.getNumber() : "");

          // 2: PI Amount
          row.createCell(2).setCellValue(pi != null && pi.getAmount() != null ? String.valueOf(pi.getAmount()) : "");

          // 3: Party Code
          row.createCell(3).setCellValue(store != null && store.getCode() != null ? store.getCode() : "");

          // 4: Party Name
          row.createCell(4).setCellValue(store != null && store.getName() != null ? store.getName() : "");

          // 5: From Date
          row.createCell(5).setCellValue(audit.getScheduledDate() != null ? audit.getScheduledDate().toString() : "");

          // 6: To Date
          String toDateVal = "";
          if (audit.getEndDate() != null) {
            toDateVal = audit.getEndDate().toString();
          } else if (audit.getScheduledDate() != null) {
            if (audit.getTimeFrom() != null && audit.getTimeTo() != null && audit.getTimeTo().isBefore(audit.getTimeFrom())) {
              toDateVal = audit.getScheduledDate().plusDays(1).toString();
            } else {
              toDateVal = audit.getScheduledDate().toString();
            }
          }
          row.createCell(6).setCellValue(toDateVal);

          // 7: From Time
          row.createCell(7).setCellValue(audit.getTimeFrom() != null ? audit.getTimeFrom().toString() : "");

          // 8: To Time
          row.createCell(8).setCellValue(audit.getTimeTo() != null ? audit.getTimeTo().toString() : "");

          // 9: Shift
          String shiftStr = "";
          if (store != null && store.getShift() != null) {
            shiftStr = store.getShift() == Shift.DAY_SHIFT ? "Day shift" : "Night shift";
          }
          row.createCell(9).setCellValue(shiftStr);

          // 10: Brand
          row.createCell(10).setCellValue(brand != null && brand.getName() != null ? brand.getName() : "");

          // 11: City
          row.createCell(11).setCellValue(store != null && store.getCity() != null ? store.getCity().getName() : "");

          // 12: Metro/Non-Metro*
          row.createCell(12).setCellValue(Audit.formatMetroLabel(audit.getIsMetro()));

          // 13: GSTIN*
          row.createCell(13).setCellValue(store != null && store.getGstin() != null ? store.getGstin() : "");

          // 14: Phone
          row.createCell(14).setCellValue(store != null && store.getPhoneNum() != null ? store.getPhoneNum() : "");

          // 15: Email
          row.createCell(15).setCellValue(store != null && store.getEmail() != null ? store.getEmail() : "");

          // 16: Address
          row.createCell(16).setCellValue(store != null && store.getAddress() != null ? store.getAddress() : "");

          // 17: Type
          row.createCell(17).setCellValue(store != null && store.getStoreType() != null ? StoreService.formatStoreType(store.getStoreType()) : "");

          // 18: SOH
          row.createCell(18).setCellValue(audit.getStockQty() != null ? String.valueOf(audit.getStockQty()) : "");

          // 19: Stock Value
          row.createCell(19).setCellValue(audit.getStockValue() != null ? String.valueOf(audit.getStockValue()) : "");

          // 20: Sub/Super-stockist
          String stockistStr = "";
          if (store != null && store.getStockistType() != null) {
            stockistStr = store.getStockistType() == StockistType.SUPER_STOCKIST ? "Super-stockist" : "Sub-stockist";
          }
          row.createCell(20).setCellValue(stockistStr);

          // 21: Internal Team
          row.createCell(21).setCellValue(internalTeam);

          // 22: Vendor, 23: Vendor Phone No.s, 24: Vendor Day Fee, 25: Vendor Night Fee
          row.createCell(22).setCellValue(String.join(", ", vendorNamesList));
          row.createCell(23).setCellValue(String.join(", ", vendorPhonesList));
          row.createCell(24).setCellValue(String.join(", ", vendorDayFeesList));
          row.createCell(25).setCellValue(String.join(", ", vendorNightFeesList));

          // 26: Vendor Agents, 27: Vendor Agent Phone No.s
          row.createCell(26).setCellValue(String.join(", ", agentNamesList));
          row.createCell(27).setCellValue(String.join(", ", agentPhonesList));

          // 28: Freelancers, 29: Freelancers Phone No.s, 30: Freelancers Fee
          row.createCell(28).setCellValue(String.join(", ", flNamesList));
          row.createCell(29).setCellValue(String.join(", ", flPhonesList));
          row.createCell(30).setCellValue(String.join(", ", flFeesList));

          // 31: Note
          row.createCell(31).setCellValue(audit.getNote() != null ? audit.getNote() : "");

          // 32: Update note (leave blank for PM)
          row.createCell(32).setCellValue("");
        }
      }

      for (int i = 0; i < headers.length; i++) {
        sheet.autoSizeColumn(i);
        sheet.setColumnWidth(i, Math.max(sheet.getColumnWidth(i) + 1200, 3600));
      }

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      workbook.write(baos);
      return baos.toByteArray();
    }
  }

  /**
   * Column index mapping for the update template.
   */
  public static class UpdateColumnMapping {
    public boolean isOyo = false;
    public int auditIdCol = -1;
    public int clientCol = -1;
    public int rbmCol = -1;
    public int rbmNumCol = -1;
    public int proformaNumCol = -1;
    public int proformaAmountCol = -1;
    public int storeCodeCol = -1;
    public int storeCol = -1;
    public int hotelNameCol = -1;
    public int operatorCol = -1;
    public int totalRoomsCol = -1;
    public int clusterCol = -1;
    public int hubCol = -1;
    public int landmarkCol = -1;
    public int pinCol = -1;
    public int mapLinkCol = -1;
    public int fromDateCol = -1;
    public int toDateCol = -1;
    public int scheduledDateCol = -1;
    public int shiftCol = -1;
    public int fromTimeCol = -1;
    public int toTimeCol = -1;
    public int brandCol = -1;
    public int cityCol = -1;
    public int metroCol = -1;
    public int gstinCol = -1;
    public int phoneCol = -1;
    public int emailCol = -1;
    public int addressCol = -1;
    public int storeTypeCol = -1;
    public int sohCol = -1;
    public int stockValueCol = -1;
    public int commercialCol = -1;
    public int stockistTypeCol = -1;
    public int internalTeamCol = -1;
    public int vendorCol = -1;
    public int vendorPhoneCol = -1;
    public int vendorFeeCol = -1;
    public int vendorDayFeeCol = -1;
    public int vendorNightFeeCol = -1;
    public int vendorAgentCol = -1;
    public int vendorAgentPhoneCol = -1;
    public int freelancerCol = -1;
    public int freelancerPhoneCol = -1;
    public int freelancerFeeCol = -1;
    public int noteCol = -1;
    public int updateNoteCol = -1;

    public static UpdateColumnMapping fromHeaderRow(Row headerRow, DataFormatter formatter) {
      UpdateColumnMapping m = new UpdateColumnMapping();
      if (headerRow == null) return m;

      for (int i = 0; i < headerRow.getLastCellNum(); i++) {
        Cell cell = headerRow.getCell(i);
        if (cell == null) continue;
        String val =
            formatter
                .formatCellValue(cell)
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace("*", "")
                .replaceAll("[^a-z0-9]", "");

        switch (val) {
          case "auditid":
          case "id":
            if (m.auditIdCol == -1) m.auditIdCol = i;
            break;
          case "client":
          case "clientname":
            if (m.clientCol == -1) m.clientCol = i;
            break;
          case "rbm":
          case "regionalbizmgr":
          case "regionalbusinessmanager":
            if (m.rbmCol == -1) m.rbmCol = i;
            break;
          case "rmbno":
          case "rbmno":
          case "rmbnum":
          case "rbmnum":
          case "rbmphoneno":
          case "rbmphonenum":
          case "rmbphoneno":
          case "rmbphonenum":
          case "rmbnumber":
          case "rbmnumber":
            if (m.rbmNumCol == -1) m.rbmNumCol = i;
            break;
          case "proformano":
          case "proformanum":
          case "proformanumber":
          case "pino":
          case "pinum":
          case "pinumber":
          case "proforma":
            if (m.proformaNumCol == -1) m.proformaNumCol = i;
            break;
          case "proformaamount":
          case "piamount":
          case "proformaamt":
          case "amount":
            if (m.proformaAmountCol == -1) m.proformaAmountCol = i;
            break;
          case "partyname":
          case "party":
          case "store":
          case "storename":
            if (m.storeCol == -1) m.storeCol = i;
            break;
          case "oyoname":
            if (m.storeCol == -1) m.storeCol = i;
            m.isOyo = true;
            break;
          case "hotelname":
          case "hotel":
            if (m.hotelNameCol == -1) m.hotelNameCol = i;
            m.isOyo = true;
            break;
          case "operator":
            if (m.operatorCol == -1) m.operatorCol = i;
            m.isOyo = true;
            break;
          case "totalrooms":
          case "rooms":
            if (m.totalRoomsCol == -1) m.totalRoomsCol = i;
            m.isOyo = true;
            break;
          case "cluster":
            if (m.clusterCol == -1) m.clusterCol = i;
            m.isOyo = true;
            break;
          case "hub":
            if (m.hubCol == -1) m.hubCol = i;
            m.isOyo = true;
            break;
          case "landmark":
            if (m.landmarkCol == -1) m.landmarkCol = i;
            break;
          case "pin":
          case "pincode":
          case "postalcode":
            if (m.pinCol == -1) m.pinCol = i;
            break;
          case "maplink":
          case "map":
          case "maps":
          case "googlemaps":
          case "mapslink":
            if (m.mapLinkCol == -1) m.mapLinkCol = i;
            m.isOyo = true;
            break;
          case "storecode":
          case "partycode":
          case "code":
            if (m.storeCodeCol == -1) m.storeCodeCol = i;
            break;
          case "phone":
          case "phonenum":
          case "phonenumber":
            if (m.phoneCol == -1) m.phoneCol = i;
            break;
          case "email":
            if (m.emailCol == -1) m.emailCol = i;
            break;
          case "typestoredistributorwarehouse":
          case "storedistributorwarehouse":
          case "typewarehousestore":
          case "storetype":
          case "type":
          case "warehousestore":
            if (m.storeTypeCol == -1) m.storeTypeCol = i;
            break;
          case "supersubstockistdistributor":
          case "subsuperstockistdistributor":
          case "subsuperstockist":
          case "supersubstockist":
          case "stockisttype":
          case "stockist":
            if (m.stockistTypeCol == -1) m.stockistTypeCol = i;
            break;
          case "commercial":
          case "commercialtype":
          case "commercialterms":
            if (m.commercialCol == -1) m.commercialCol = i;
            break;
          case "shift":
            if (m.shiftCol == -1) m.shiftCol = i;
            break;
          case "address":
            if (m.addressCol == -1) m.addressCol = i;
            break;
          case "city":
            if (m.cityCol == -1) m.cityCol = i;
            break;
          case "metrononmetro":
          case "ismetro":
          case "metro":
          case "metroclassification":
          case "metrostatus":
            if (m.metroCol == -1) m.metroCol = i;
            break;
          case "gstin":
          case "gstno":
          case "gstnumber":
          case "gst":
            if (m.gstinCol == -1) m.gstinCol = i;
            break;
          case "brand":
            if (m.brandCol == -1) m.brandCol = i;
            break;
          case "soh":
          case "stockqty":
          case "stockonhand":
            if (m.sohCol == -1) m.sohCol = i;
            break;
          case "stockvalue":
          case "value":
            if (m.stockValueCol == -1) m.stockValueCol = i;
            break;
          case "scheduleddate":
          case "auditdate":
          case "date":
          case "fromdate":
          case "fromauditdate":
          case "startdate":
            if (m.fromDateCol == -1) {
              m.fromDateCol = i;
              m.scheduledDateCol = i;
            }
            break;
          case "todate":
          case "toauditdate":
          case "enddate":
            if (m.toDateCol == -1) m.toDateCol = i;
            break;
          case "fromtime":
          case "timefrom":
          case "from":
          case "starttime":
            if (m.fromTimeCol == -1) m.fromTimeCol = i;
            break;
          case "totime":
          case "timeto":
          case "to":
          case "endtime":
            if (m.toTimeCol == -1) m.toTimeCol = i;
            break;
          case "internalteam":
          case "internalteams":
          case "auditors":
          case "internalauditors":
            if (m.internalTeamCol == -1) m.internalTeamCol = i;
            break;
          case "vendor":
          case "vendors":
            if (m.vendorCol == -1) m.vendorCol = i;
            break;
          case "vendorphonenos":
          case "vendorphoneno":
          case "vendorphonenum":
          case "vendorphone":
          case "vendorphones":
            if (m.vendorPhoneCol == -1) m.vendorPhoneCol = i;
            break;
          case "vendorfee":
          case "vendorfees":
            if (m.vendorFeeCol == -1) m.vendorFeeCol = i;
            break;
          case "vendordayfee":
          case "vendordayfees":
            if (m.vendorDayFeeCol == -1) m.vendorDayFeeCol = i;
            break;
          case "vendornightfee":
          case "vendornightfees":
            if (m.vendorNightFeeCol == -1) m.vendorNightFeeCol = i;
            break;
          case "vendoragents":
          case "vendoragent":
          case "variables":
          case "variable":
            if (m.vendorAgentCol == -1) m.vendorAgentCol = i;
            break;
          case "vendoragentphonenos":
          case "vendoragentphoneno":
          case "vendoragentphone":
          case "variablephone":
            if (m.vendorAgentPhoneCol == -1) m.vendorAgentPhoneCol = i;
            break;
          case "freelancers":
          case "freelancer":
            if (m.freelancerCol == -1) m.freelancerCol = i;
            break;
          case "freelancersphonenos":
          case "freelancersphoneno":
          case "freelancerphoneno":
          case "freelancerphone":
          case "freelancersphone":
            if (m.freelancerPhoneCol == -1) m.freelancerPhoneCol = i;
            break;
          case "freelancersfee":
          case "freelancerfee":
            if (m.freelancerFeeCol == -1) m.freelancerFeeCol = i;
            break;
          case "note":
          case "remarks":
            if (m.noteCol == -1) m.noteCol = i;
            break;
          case "updatenote":
          case "updatenotes":
          case "reason":
          case "updateremarks":
          case "reasonforupdate":
            if (m.updateNoteCol == -1) m.updateNoteCol = i;
            break;
          default:
            break;
        }
      }
      if (m.hubCol != -1 || m.hotelNameCol != -1 || m.clusterCol != -1 || m.operatorCol != -1 || m.totalRoomsCol != -1 || m.mapLinkCol != -1) {
        m.isOyo = true;
      }
      return m;
    }
  }

  /**
   * Validates an audit update spreadsheet according to the PM requirements.
   */
  public AuditsValidationResponse validateAuditsUpdateFile(
      MultipartFile file, Map<Integer, String> cityOverrides, Map<Integer, String> auditorOverrides) {
    if (file == null || file.isEmpty()) {
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Excel file must be provided"), List.of(), List.of(), List.of());
    }

    Workbook workbook;
    try {
      workbook = WorkbookFactory.create(file.getInputStream());
    } catch (Exception e) {
      log.error("Failed to parse audits update Excel file", e);
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Failed to parse Excel file: " + e.getMessage()), List.of(), List.of(), List.of());
    }

    if (workbook.getNumberOfSheets() == 0) {
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Excel file contains no worksheets"), List.of(), List.of(), List.of());
    }

    Sheet sheet = workbook.getSheetAt(0);
    if (sheet == null || sheet.getLastRowNum() < 1) {
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Excel sheet contains no data rows"), List.of(), List.of(), List.of());
    }

    Row headerRow = sheet.getRow(0);
    if (headerRow == null) {
      return new AuditsValidationResponse(
          false, 0, 1, List.of("Header row is missing in the file"), List.of(), List.of(), List.of());
    }

    UpdateColumnMapping mapping = UpdateColumnMapping.fromHeaderRow(headerRow, dataFormatter);
    List<String> fileErrors = new ArrayList<>();

    if (mapping.isOyo) {
      List<String> missingCols = new ArrayList<>();
      if (mapping.auditIdCol == -1) missingCols.add("Audit ID");
      if (mapping.updateNoteCol == -1) missingCols.add("Update note*");
      if (mapping.proformaNumCol == -1) missingCols.add("PI No.*");
      if (mapping.storeCodeCol == -1) missingCols.add("Code*");
      if (mapping.storeCol == -1) missingCols.add("Oyo Name*");
      if (mapping.cityCol == -1) missingCols.add("City*");
      if (mapping.metroCol == -1) missingCols.add("Metro/Non-Metro*");
      if (mapping.hubCol == -1) missingCols.add("Hub*");
      if (mapping.addressCol == -1) missingCols.add("Address*");

      if (!missingCols.isEmpty()) {
        fileErrors.add("Missing required column(s): " + String.join(", ", missingCols));
      }
    } else {
      if (mapping.auditIdCol == -1) {
        fileErrors.add("Missing required column: 'Audit ID' is required to identify audits to update");
      }
      if (mapping.updateNoteCol == -1) {
        fileErrors.add("Missing required column: 'Update note*' is mandatory for updating audits");
      }
      if (mapping.fromDateCol == -1) {
        fileErrors.add("Missing required column: 'From Date*' is mandatory for updating audits");
      }
      if (mapping.toDateCol == -1) {
        fileErrors.add("Missing required column: 'To Date*' is mandatory for updating audits");
      }
      if (mapping.fromTimeCol == -1) {
        fileErrors.add("Missing required column: 'From Time*' is mandatory for updating audits");
      }
      if (mapping.toTimeCol == -1) {
        fileErrors.add("Missing required column: 'To Time*' is mandatory for updating audits");
      }
      if (mapping.shiftCol == -1) {
        fileErrors.add("Missing required column: 'Shift*' is mandatory for updating audits");
      }
      if (mapping.metroCol == -1) {
        fileErrors.add("Missing required column: 'Metro/Non-Metro*' is mandatory for updating audits");
      }
      if (mapping.gstinCol == -1) {
        fileErrors.add("Missing required column: 'GSTIN*' is mandatory for updating audits");
      }
    }

    if (!fileErrors.isEmpty()) {
      return new AuditsValidationResponse(
          false, 0, fileErrors.size(), fileErrors, List.of(), List.of(), List.of());
    }

    List<String> columns =
        mapping.isOyo
            ? List.of(
                "auditId",
                "proformaNum",
                "proformaAmount",
                "partyCode",
                "partyName",
                "hotelName",
                "operator",
                "totalRooms",
                "city",
                "isMetro",
                "cluster",
                "hub",
                "landmark",
                "address",
                "pin",
                "mapLink",
                "phone",
                "internalTeam",
                "vendor",
                "vendorPhone",
                "vendorFee",
                "vendorAgents",
                "vendorAgentPhone",
                "freelancers",
                "freelancerPhone",
                "freelancerFee",
                "note",
                "updateNote")
            : List.of(
                "auditId",
                "proformaNum",
                "proformaAmount",
                "partyCode",
                "partyName",
                "fromDate",
                "toDate",
                "fromTime",
                "toTime",
                "shift",
                "brand",
                "city",
                "isMetro",
                "gstin",
                "phone",
                "email",
                "address",
                "type",
                "soh",
                "stockValue",
                "stockistType",
                "internalTeam",
                "vendor",
                "vendorPhone",
                "vendorFee",
                "vendorAgents",
                "vendorAgentPhone",
                "freelancers",
                "freelancerPhone",
                "freelancerFee",
                "note",
                "updateNote");

    List<AuditCellError> cellErrors = new ArrayList<>();
    List<Map<String, Object>> rows = new ArrayList<>();
    int dataRowCount = 0;

    // Preload database caches
    Map<String, Client> clientsByName =
        clientRepo.findAll().stream()
            .collect(Collectors.toMap(c -> c.getName().trim().toLowerCase(Locale.ROOT), c -> c, (a, b) -> a));
    Map<String, City> citiesByName =
        cityRepo.findAll().stream()
            .collect(Collectors.toMap(c -> c.getName().trim().toLowerCase(Locale.ROOT), c -> c, (a, b) -> a));
    Map<String, Employee> employeesByName =
        internalAuditorRepo.findAll().stream()
            .collect(Collectors.toMap(e -> e.getName().trim().toLowerCase(Locale.ROOT), e -> e, (a, b) -> a));

    List<Vendor> existingVendors = vendorRepo.findAll();
    List<Variable> existingVariables = variableRepo.findAll();
    List<Freelancer> existingFreelancers = freelancerRepo.findAll();

    Set<Long> batchAuditIds = new HashSet<>();
    for (int r = 1; r <= sheet.getLastRowNum(); r++) {
      Row row = sheet.getRow(r);
      if (row == null || isRowEmpty(row)) continue;
      String rawId = getCellStr(row, mapping.auditIdCol);
      if (!rawId.isBlank()) {
        try {
          batchAuditIds.add(Long.parseLong(rawId.replace(".0", "").trim()));
        } catch (NumberFormatException ignored) {
        }
      }
    }
    AuditScheduleOverlapHelper.AssignmentIndex overlapIndex =
        AuditScheduleOverlapHelper.AssignmentIndex.load(
            assignedEmpRepo, assignedAgentRepo, assignedFreelancerRepo, batchAuditIds);

    for (int r = 1; r <= sheet.getLastRowNum(); r++) {
      Row row = sheet.getRow(r);
      if (row == null || isRowEmpty(row)) continue;
      dataRowCount++;
      int displayRowNum = r + 1;
      int dataRowIndex = dataRowCount - 1;

      Map<String, Object> rowMap = new LinkedHashMap<>();
      Map<String, String> rowErrors = new HashMap<>();

      // 1. Audit ID
      String auditIdRaw = getCellStr(row, mapping.auditIdCol);
      rowMap.put("auditId", auditIdRaw);
      Audit audit = null;
      if (auditIdRaw.isBlank()) {
        String msg = "Audit ID is required";
        rowErrors.put("auditId", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "auditId", "Audit ID", msg, auditIdRaw));
      } else {
        try {
          Long id = Long.parseLong(auditIdRaw.replace(".0", "").trim());
          Optional<Audit> aOpt = auditRepo.findById(id);
          if (aOpt.isEmpty()) {
            String msg = "Audit ID " + id + " does not exist in the database";
            rowErrors.put("auditId", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "auditId", "Audit ID", msg, auditIdRaw));
          } else {
            audit = aOpt.get();
          }
        } catch (NumberFormatException e) {
          String msg = "Audit ID must be a valid number";
          rowErrors.put("auditId", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "auditId", "Audit ID", msg, auditIdRaw));
        }
      }

      // 2. Update Note
      String updateNoteRaw = getCellStr(row, mapping.updateNoteCol);
      rowMap.put("updateNote", updateNoteRaw);

      if (mapping.isOyo) {
        // Oyo Fields
        String proformaNumRaw = getCellStr(row, mapping.proformaNumCol);
        String proformaAmountRaw = getCellStr(row, mapping.proformaAmountCol);
        rowMap.put("proformaNum", proformaNumRaw);
        rowMap.put("proformaAmount", proformaAmountRaw);

        if (audit != null) {
          ProformaInvoice existingPi = audit.getProforma();
          String currentPiNum = existingPi != null && existingPi.getNumber() != null ? existingPi.getNumber().trim() : "";
          if (!proformaNumRaw.isBlank() && !proformaNumRaw.equalsIgnoreCase(currentPiNum)) {
            String msg = "Changing PI number is disallowed (current: " + (currentPiNum.isEmpty() ? "None" : currentPiNum) + ")";
            rowErrors.put("proformaNum", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, proformaNumRaw));
          }

          if (!proformaAmountRaw.isBlank() && existingPi != null && existingPi.getAmount() != null) {
            try {
              int enteredAmt = Integer.parseInt(proformaAmountRaw.replace(",", "").replace(".0", "").trim());
              if (enteredAmt != existingPi.getAmount()) {
                String msg = "Changing PI amount is disallowed (current: " + existingPi.getAmount() + ")";
                rowErrors.put("proformaAmount", msg);
                cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "PI Amount", msg, proformaAmountRaw));
              }
            } catch (NumberFormatException ignored) {}
          }
        }

        String partyCodeRaw = getCellStr(row, mapping.storeCodeCol);
        String partyNameRaw = getCellStr(row, mapping.storeCol);
        rowMap.put("partyCode", partyCodeRaw);
        rowMap.put("partyName", partyNameRaw);

        if (partyCodeRaw.isBlank()) {
          String msg = "Code is required";
          rowErrors.put("partyCode", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "partyCode", "Code*", msg, partyCodeRaw));
        }
        if (partyNameRaw.isBlank()) {
          String msg = "Oyo Name is required";
          rowErrors.put("partyName", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "partyName", "Oyo Name*", msg, partyNameRaw));
        }

        String hotelNameRaw = getCellStr(row, mapping.hotelNameCol);
        String operatorRaw = getCellStr(row, mapping.operatorCol);
        String totalRoomsRaw = getCellStr(row, mapping.totalRoomsCol);
        String cityRaw = getCellStr(row, mapping.cityCol);
        String metroRaw = getCellStr(row, mapping.metroCol);
        String clusterRaw = getCellStr(row, mapping.clusterCol);
        String hubRaw = getCellStr(row, mapping.hubCol);
        String landmarkRaw = getCellStr(row, mapping.landmarkCol);
        String addressRaw = getCellStr(row, mapping.addressCol);
        String pinRaw = getCellStr(row, mapping.pinCol);
        String mapLinkRaw = getCellStr(row, mapping.mapLinkCol);
        String phoneRaw = getCellStr(row, mapping.phoneCol);
        String noteRaw = getCellStr(row, mapping.noteCol);

        rowMap.put("hotelName", hotelNameRaw);
        rowMap.put("operator", operatorRaw);
        rowMap.put("totalRooms", totalRoomsRaw);
        rowMap.put("city", cityRaw);
        validateMetroField(metroRaw, dataRowIndex, displayRowNum, rowMap, rowErrors, cellErrors);
        rowMap.put("cluster", clusterRaw);
        rowMap.put("hub", hubRaw);
        rowMap.put("landmark", landmarkRaw);
        rowMap.put("address", addressRaw);
        rowMap.put("pin", pinRaw);
        rowMap.put("mapLink", mapLinkRaw);
        rowMap.put("phone", phoneRaw);
        rowMap.put("note", noteRaw);

        if (cityRaw.isBlank()) {
          String msg = "City is required";
          rowErrors.put("city", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City*", msg, cityRaw));
        } else {
          String cityLookup = cityOverrides != null && cityOverrides.containsKey(displayRowNum)
              ? cityOverrides.get(displayRowNum)
              : cityRaw;
          City cityMatch = citiesByName.get(cityLookup.trim().toLowerCase(Locale.ROOT));
          if (cityMatch == null) {
            String msg = "City '" + cityRaw + "' not found in database";
            rowErrors.put("city", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City*", msg, cityRaw));
          }
        }

        if (hubRaw.isBlank()) {
          String msg = "Hub is required";
          rowErrors.put("hub", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "hub", "Hub*", msg, hubRaw));
        }
        if (addressRaw.isBlank()) {
          String msg = "Address is required";
          rowErrors.put("address", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "address", "Address*", msg, addressRaw));
        }

        if (!pinRaw.isBlank()) {
          String cleanPin = pinRaw.replaceAll("[^0-9]", "");
          if (cleanPin.length() != 6) {
            String msg = "PIN must be a 6-digit postal code";
            rowErrors.put("pin", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "pin", "PIN", msg, pinRaw));
          }
        }

        if (!totalRoomsRaw.isBlank() && !totalRoomsRaw.equalsIgnoreCase("null") && !totalRoomsRaw.equalsIgnoreCase("n/a") && !totalRoomsRaw.equalsIgnoreCase("-")) {
          try {
            int parsed = Integer.parseInt(totalRoomsRaw.replaceAll("[^0-9]", ""));
            if (parsed < 0) {
              String msg = "Total Rooms must be positive";
              rowErrors.put("totalRooms", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "totalRooms", "Total Rooms", msg, totalRoomsRaw));
            }
          } catch (NumberFormatException e) {
            String msg = "Invalid total rooms value";
            rowErrors.put("totalRooms", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "totalRooms", "Total Rooms", msg, totalRoomsRaw));
          }
        }

        boolean wasCompleted = audit != null && ("completed".equalsIgnoreCase(audit.getStatus()) || audit.getCompleted() != null);
        if (wasCompleted && updateNoteRaw.isBlank()) {
          String msg = "Update note required for updating completed audits";
          rowErrors.put("updateNote", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "updateNote", "Update note*", msg, updateNoteRaw));
        }

        // 11. Internal Team
        String internalTeamRaw = getCellStr(row, mapping.internalTeamCol);
        rowMap.put("internalTeam", internalTeamRaw);
        List<String> auditorNames = splitCommaSeparated(internalTeamRaw);
        Set<String> seenAuditorNames = new HashSet<>();
        for (String an : auditorNames) {
          String lower = an.trim().toLowerCase(Locale.ROOT);
          if (!seenAuditorNames.add(lower)) {
            String msg = "Duplicate internal auditor '" + an.trim() + "' in Internal Auditor(s)";
            rowErrors.put("internalTeam", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "internalTeam", "Internal Auditor(s)", msg, internalTeamRaw));
            break;
          }
          if (employeesByName.get(lower) == null) {
            String msg = "Internal auditor '" + an + "' not found in database";
            rowErrors.put("internalTeam", msg);
            cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "internalTeam", "Internal Auditor(s)", msg, internalTeamRaw));
            break;
          }
        }

        // 12. Vendors & Vendor Agents & Freelancers
        String vendorRaw = getCellStr(row, mapping.vendorCol);
        String vendorPhoneRaw = getCellStr(row, mapping.vendorPhoneCol);
        String vendorFeeRaw = getCellStr(row, mapping.vendorFeeCol);
        String vendorDayFeeRaw = mapping.vendorDayFeeCol != -1 ? getCellStr(row, mapping.vendorDayFeeCol) : vendorFeeRaw;
        String vendorNightFeeRaw = mapping.vendorNightFeeCol != -1 ? getCellStr(row, mapping.vendorNightFeeCol) : "";
        String agentRaw = getCellStr(row, mapping.vendorAgentCol);
        String agentPhoneRaw = getCellStr(row, mapping.vendorAgentPhoneCol);
        String flRaw = getCellStr(row, mapping.freelancerCol);
        String flPhoneRaw = getCellStr(row, mapping.freelancerPhoneCol);
        String flFeeRaw = getCellStr(row, mapping.freelancerFeeCol);

        rowMap.put("vendor", vendorRaw);
        rowMap.put("vendorPhone", vendorPhoneRaw);
        rowMap.put("vendorFee", !vendorDayFeeRaw.isBlank() ? vendorDayFeeRaw : vendorNightFeeRaw);
        rowMap.put("vendorDayFee", vendorDayFeeRaw);
        rowMap.put("vendorNightFee", vendorNightFeeRaw);
        rowMap.put("vendorAgents", agentRaw);
        rowMap.put("vendorAgentPhone", agentPhoneRaw);
        rowMap.put("freelancers", flRaw);
        rowMap.put("freelancerPhone", flPhoneRaw);
        rowMap.put("freelancerFee", flFeeRaw);

        if (audit != null && audit.getCompleted() == null && audit.getCancelled() == null) {
          Optional<AuditScheduleOverlapHelper.ScheduleWindow> targetWindowOpt =
              AuditScheduleOverlapHelper.fromAudit(audit);
          if (targetWindowOpt.isPresent()) {
            AuditScheduleOverlapHelper.ScheduleWindow targetWindow = targetWindowOpt.get();
            List<InternalAuditor> rowEmps =
                resolveUpdateAuditorsForOverlap(auditorNames, employeesByName);
            AuditScheduleOverlapHelper.recordCellConflictErrors(
                overlapIndex,
                audit.getId(),
                targetWindow,
                rowEmps,
                List.of(),
                List.of(),
                dataRowIndex,
                displayRowNum,
                rowErrors,
                cellErrors);
            overlapIndex.addAll(audit.getId(), targetWindow, rowEmps, List.of(), List.of());
          }
        }

        rowMap.put("_hasError", !rowErrors.isEmpty());
        rowMap.put("_errors", rowErrors);
        rowMap.put("_rowNumber", displayRowNum);
        rows.add(rowMap);
        continue;
      }

      // 4. PI No. & PI Amount (New PI number or amount are disallowed!)
      String proformaNumRaw = getCellStr(row, mapping.proformaNumCol);
      String proformaAmountRaw = getCellStr(row, mapping.proformaAmountCol);
      rowMap.put("proformaNum", proformaNumRaw);
      rowMap.put("proformaAmount", proformaAmountRaw);

      if (audit != null) {
        ProformaInvoice existingPi = audit.getProforma();
        String currentPiNum = existingPi != null && existingPi.getNumber() != null ? existingPi.getNumber().trim() : "";
        if (!proformaNumRaw.isBlank() && !proformaNumRaw.equalsIgnoreCase(currentPiNum)) {
          String msg = "Changing PI number is disallowed (current: " + (currentPiNum.isEmpty() ? "None" : currentPiNum) + ")";
          rowErrors.put("proformaNum", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaNum", "PI No.*", msg, proformaNumRaw));
        }

        if (!proformaAmountRaw.isBlank() && existingPi != null && existingPi.getAmount() != null) {
          try {
            int enteredAmt = Integer.parseInt(proformaAmountRaw.replace(",", "").replace(".0", "").trim());
            if (enteredAmt != existingPi.getAmount()) {
              String msg = "Changing PI amount is disallowed (current: " + existingPi.getAmount() + ")";
              rowErrors.put("proformaAmount", msg);
              cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "proformaAmount", "PI Amount", msg, proformaAmountRaw));
            }
          } catch (NumberFormatException ignored) {}
        }
      }

      // 5. Party Code & Party Name (Can be changed)
      String partyCodeRaw = getCellStr(row, mapping.storeCodeCol);
      String partyNameRaw = getCellStr(row, mapping.storeCol);
      rowMap.put("partyCode", partyCodeRaw);
      rowMap.put("partyName", partyNameRaw);

      // 6. From Date & To Date (Mandatory for retail bulk update)
      String fromDateRaw = getCellStr(row, mapping.fromDateCol != -1 ? mapping.fromDateCol : mapping.scheduledDateCol);
      String toDateRaw = getCellStr(row, mapping.toDateCol);
      rowMap.put("fromDate", fromDateRaw);
      rowMap.put("toDate", toDateRaw);
      rowMap.put("auditDate", fromDateRaw);

      LocalDate parsedFromDate = null;
      if (fromDateRaw.isBlank()) {
        String msg = "From date is required";
        rowErrors.put("fromDate", msg);
        rowErrors.put("auditDate", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromDate", "From Date*", msg, ""));
      } else {
        parsedFromDate = parseAnyDate(fromDateRaw);
        if (parsedFromDate == null) {
          String msg = "Invalid from date '" + fromDateRaw + "'. Expected format: YYYY-MM-DD or DD/MM/YYYY";
          rowErrors.put("fromDate", msg);
          rowErrors.put("auditDate", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromDate", "From Date*", msg, fromDateRaw));
        }
      }
      LocalDate parsedDate = parsedFromDate;

      LocalDate parsedToDate = null;
      if (toDateRaw.isBlank()) {
        String msg = "To date is required";
        rowErrors.put("toDate", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toDate", "To Date*", msg, ""));
      } else {
        parsedToDate = parseAnyDate(toDateRaw);
        if (parsedToDate == null) {
          String msg = "Invalid to date '" + toDateRaw + "'. Expected format: YYYY-MM-DD or DD/MM/YYYY";
          rowErrors.put("toDate", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toDate", "To Date*", msg, toDateRaw));
        } else if (parsedFromDate != null && parsedToDate.isBefore(parsedFromDate)) {
          String msg = "To date cannot be earlier than From date";
          rowErrors.put("toDate", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toDate", "To Date*", msg, toDateRaw));
        }
      }

      // Check if update note is required: when audit date changed or audit is completed
      boolean wasCompleted = audit != null && ("completed".equalsIgnoreCase(audit.getStatus()) || audit.getCompleted() != null);
      boolean isDateChanged = audit != null && audit.getScheduledDate() != null && !Objects.equals(parsedDate, audit.getScheduledDate());

      if (isDateChanged && updateNoteRaw.isBlank()) {
        String msg = "Update note required when changing audit date";
        rowErrors.put("updateNote", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "updateNote", "Update note*", msg, updateNoteRaw));
      } else if (wasCompleted && updateNoteRaw.isBlank()) {
        String msg = "Update note required for updating completed audits";
        rowErrors.put("updateNote", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "updateNote", "Update note*", msg, updateNoteRaw));
      }

      // 7. Shift (Mandatory)
      String shiftRaw = getCellStr(row, mapping.shiftCol);
      rowMap.put("shift", shiftRaw);
      if (shiftRaw.isBlank()) {
        String msg = "Shift is required ('Day shift' or 'Night shift')";
        rowErrors.put("shift", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "shift", "Shift*", msg, ""));
      } else {
        Shift s = parseShift(shiftRaw);
        if (s == null) {
          String msg = "Invalid shift '" + shiftRaw + "'. Expected 'Day shift' or 'Night shift'";
          rowErrors.put("shift", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "shift", "Shift*", msg, shiftRaw));
        }
      }

      // 8. From Time & To Time (Mandatory)
      String fromTimeRaw = getCellStr(row, mapping.fromTimeCol);
      String toTimeRaw = getCellStr(row, mapping.toTimeCol);
      rowMap.put("fromTime", fromTimeRaw);
      rowMap.put("toTime", toTimeRaw);
      LocalTime parsedFrom = null;
      LocalTime parsedTo = null;

      if (fromTimeRaw.isBlank()) {
        String msg = "From time is required";
        rowErrors.put("fromTime", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromTime", "From Time*", msg, ""));
      } else {
        parsedFrom = parseAnyTime(fromTimeRaw);
        if (parsedFrom == null) {
          String msg = "Invalid from time '" + fromTimeRaw + "'";
          rowErrors.put("fromTime", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "fromTime", "From Time*", msg, fromTimeRaw));
        }
      }

      if (toTimeRaw.isBlank()) {
        String msg = "To time is required";
        rowErrors.put("toTime", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toTime", "To Time*", msg, ""));
      } else {
        parsedTo = parseAnyTime(toTimeRaw);
        if (parsedTo == null) {
          String msg = "Invalid to time '" + toTimeRaw + "'";
          rowErrors.put("toTime", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toTime", "To Time*", msg, toTimeRaw));
        }
      }

      if (parsedFromDate != null && parsedToDate != null && parsedFromDate.isEqual(parsedToDate) && parsedFrom != null && parsedTo != null) {
        if (parsedTo.equals(parsedFrom)) {
          String msg = "Departure time cannot be the same as arrival time";
          rowErrors.put("toTime", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "toTime", "To Time*", msg, toTimeRaw));
        }
      }

      // 9. Brand & City (Can be changed)
      String brandRaw = getCellStr(row, mapping.brandCol);
      String cityRaw = getCellStr(row, mapping.cityCol);
      String metroRaw = getCellStr(row, mapping.metroCol);
      rowMap.put("brand", brandRaw);
      rowMap.put("city", cityRaw);
      validateMetroField(metroRaw, dataRowIndex, displayRowNum, rowMap, rowErrors, cellErrors);

      if (brandRaw.isBlank()) {
        String msg = "Brand is required";
        rowErrors.put("brand", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "brand", "Brand*", msg, brandRaw));
      } else {
        try {
          resolveRetailBrandForUpdate(audit, brandRaw.trim(), null);
        } catch (ResponseStatusException ex) {
          String msg = ex.getReason() != null ? ex.getReason() : "Invalid brand";
          rowErrors.put("brand", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "brand", "Brand*", msg, brandRaw));
        }
      }

      if (cityRaw.isBlank()) {
        String msg = "City is required";
        rowErrors.put("city", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City*", msg, cityRaw));
      } else {
        String cityLookup = cityOverrides != null && cityOverrides.containsKey(displayRowNum)
            ? cityOverrides.get(displayRowNum)
            : cityRaw;
        City cityMatch = citiesByName.get(cityLookup.trim().toLowerCase(Locale.ROOT));
        if (cityMatch == null) {
          String msg = "City '" + cityRaw + "' not found in database";
          rowErrors.put("city", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "city", "City*", msg, cityRaw));
        }
      }

      // 10. GSTIN, Phone, Email, Address, Type, SOH, Stock Value, Commercial, StockistType
      String gstinRaw = getCellStr(row, mapping.gstinCol).trim().toUpperCase(Locale.ROOT);
      rowMap.put("gstin", gstinRaw);
      if (gstinRaw.isBlank()) {
        String msg = "GSTIN is required";
        rowErrors.put("gstin", msg);
        cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "gstin", "GSTIN*", msg, ""));
      }
      String phoneRaw = getCellStr(row, mapping.phoneCol);
      String emailRaw = getCellStr(row, mapping.emailCol);
      String addressRaw = getCellStr(row, mapping.addressCol);
      String typeRaw = getCellStr(row, mapping.storeTypeCol);
      String sohRaw = getCellStr(row, mapping.sohCol);
      String stockValueRaw = getCellStr(row, mapping.stockValueCol);
      String commercialRaw = getCellStr(row, mapping.commercialCol);
      String stockistRaw = getCellStr(row, mapping.stockistTypeCol);
      String noteRaw = getCellStr(row, mapping.noteCol);

      rowMap.put("phone", phoneRaw);
      rowMap.put("email", emailRaw);
      rowMap.put("address", addressRaw);
      rowMap.put("type", typeRaw);
      rowMap.put("soh", sohRaw);
      rowMap.put("stockValue", stockValueRaw);
      rowMap.put("commercial", commercialRaw);
      rowMap.put("stockistType", stockistRaw);
      rowMap.put("note", noteRaw);

      if (!typeRaw.isBlank()) {
        StoreType parsedType = StoreService.parseStoreType(typeRaw);
        if (parsedType == null) {
          String msg =
              "Store type '"
                  + typeRaw.trim()
                  + "' is invalid. Must be one of: Store, Distributor, or Warehouse";
          rowErrors.put("type", msg);
          cellErrors.add(
              new AuditCellError(
                  dataRowIndex,
                  displayRowNum,
                  "type",
                  "Type (Store, Distributor, Warehouse)*",
                  msg,
                  typeRaw));
        } else {
          rowMap.put("type", StoreService.formatStoreType(parsedType));
        }
      }

      // 11. Internal Team
      String internalTeamRaw = getCellStr(row, mapping.internalTeamCol);
      rowMap.put("internalTeam", internalTeamRaw);
      List<String> auditorNames = splitCommaSeparated(internalTeamRaw);
      Set<String> seenAuditorNames = new HashSet<>();
      for (String an : auditorNames) {
        String lower = an.trim().toLowerCase(Locale.ROOT);
        if (!seenAuditorNames.add(lower)) {
          String msg = "Duplicate internal auditor '" + an.trim() + "' in Internal Team";
          rowErrors.put("internalTeam", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "internalTeam", "Internal Team", msg, internalTeamRaw));
          break;
        }
        if (employeesByName.get(lower) == null) {
          String msg = "Internal auditor '" + an + "' not found in database";
          rowErrors.put("internalTeam", msg);
          cellErrors.add(new AuditCellError(dataRowIndex, displayRowNum, "internalTeam", "Internal Team", msg, internalTeamRaw));
          break;
        }
      }

      // 12. Vendors & Vendor Agents & Freelancers
      String vendorRaw = getCellStr(row, mapping.vendorCol);
      String vendorPhoneRaw = getCellStr(row, mapping.vendorPhoneCol);
      String vendorFeeRaw = getCellStr(row, mapping.vendorFeeCol);
      String vendorDayFeeRaw = mapping.vendorDayFeeCol != -1 ? getCellStr(row, mapping.vendorDayFeeCol) : vendorFeeRaw;
      String vendorNightFeeRaw = mapping.vendorNightFeeCol != -1 ? getCellStr(row, mapping.vendorNightFeeCol) : "";
      String agentRaw = getCellStr(row, mapping.vendorAgentCol);
      String agentPhoneRaw = getCellStr(row, mapping.vendorAgentPhoneCol);
      String flRaw = getCellStr(row, mapping.freelancerCol);
      String flPhoneRaw = getCellStr(row, mapping.freelancerPhoneCol);
      String flFeeRaw = getCellStr(row, mapping.freelancerFeeCol);

      rowMap.put("vendor", vendorRaw);
      rowMap.put("vendorPhone", vendorPhoneRaw);
      rowMap.put("vendorFee", !vendorDayFeeRaw.isBlank() ? vendorDayFeeRaw : vendorNightFeeRaw);
      rowMap.put("vendorDayFee", vendorDayFeeRaw);
      rowMap.put("vendorNightFee", vendorNightFeeRaw);
      rowMap.put("vendorAgents", agentRaw);
      rowMap.put("vendorAgentPhone", agentPhoneRaw);
      rowMap.put("freelancers", flRaw);
      rowMap.put("freelancerPhone", flPhoneRaw);
      rowMap.put("freelancerFee", flFeeRaw);

      if ((audit == null || (audit.getCompleted() == null && audit.getCancelled() == null))
          && parsedFromDate != null
          && parsedFrom != null
          && parsedTo != null) {
        Optional<AuditScheduleOverlapHelper.ScheduleWindow> targetWindowOpt =
            AuditScheduleOverlapHelper.computeWindow(parsedFromDate, parsedToDate, parsedFrom, parsedTo);
        if (targetWindowOpt.isPresent()) {
          AuditScheduleOverlapHelper.ScheduleWindow targetWindow = targetWindowOpt.get();
          List<InternalAuditor> rowEmps =
              resolveUpdateAuditorsForOverlap(auditorNames, employeesByName);
          List<Freelancer> rowFls = resolveUpdateFreelancersForOverlap(flRaw, flPhoneRaw);
          List<Variable> rowVars =
              resolveUpdateVariablesForOverlap(
                  vendorRaw, vendorPhoneRaw, agentRaw, agentPhoneRaw, existingVariables);
          Long rowAuditId = audit != null ? audit.getId() : (-1L - dataRowIndex);
          AuditScheduleOverlapHelper.recordCellConflictErrors(
              overlapIndex,
              rowAuditId,
              targetWindow,
              rowEmps,
              rowVars,
              rowFls,
              dataRowIndex,
              displayRowNum,
              rowErrors,
              cellErrors);
          overlapIndex.addAll(rowAuditId, targetWindow, rowEmps, rowVars, rowFls);
        }
      }

      rowMap.put("_hasError", !rowErrors.isEmpty());
      rowMap.put("_errors", rowErrors);
      rowMap.put("_rowNumber", displayRowNum);
      rows.add(rowMap);
    }

    boolean valid = cellErrors.isEmpty() && fileErrors.isEmpty();
    return new AuditsValidationResponse(valid, dataRowCount, cellErrors.size(), fileErrors, cellErrors, rows, columns);
  }

  /**
   * Applies the verified audit updates from the Excel file.
   */
  @Transactional(rollbackFor = Exception.class)
  public Map<String, Object> updateAuditsFromExcel(
      MultipartFile file, Map<Integer, String> cityOverrides, Map<Integer, String> auditorOverrides) {
    AuditsValidationResponse validation = validateAuditsUpdateFile(file, cityOverrides, auditorOverrides);
    if (!validation.valid()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Excel update file contains " + validation.errorCount() + " error(s). Please fix before applying.");
    }

    String currentUserName = SecurityUtils.getCurrentUserEmail().orElse("Project Manager");
    String currentUserEmail = SecurityUtils.getCurrentUserEmail().orElse(null);

    int updatedCount = 0;
    int rescheduledCount = 0;
    int postCompletionCount = 0;
    int unassignedCount = 0;

    for (Map<String, Object> rowMap : validation.rows()) {
      Long auditId = Long.parseLong(String.valueOf(rowMap.get("auditId")).replace(".0", "").trim());
      Audit audit = auditRepo.findById(auditId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit " + auditId + " not found"));

      SingleAuditUpdateResult res = applyAuditUpdate(audit, rowMap, currentUserName, currentUserEmail);
      updatedCount++;
      if (res.rescheduled()) rescheduledCount++;
      if (res.postCompletionChangeLogged()) postCompletionCount++;
      unassignedCount += res.unassignedCount();
    }

    return Map.of(
        "updatedCount", updatedCount,
        "rescheduledCount", rescheduledCount,
        "postCompletionChangeCount", postCompletionCount,
        "unassignedAuditorCount", unassignedCount);
  }

  public record SingleAuditUpdateResult(
      boolean rescheduled,
      boolean postCompletionChangeLogged,
      int unassignedCount) {}

  @Transactional(rollbackFor = Exception.class)
  public Map<String, Object> updateSingleAudit(Long auditId, Map<String, Object> rowMap) {
    Audit audit =
        auditRepo
            .findById(auditId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Audit " + auditId + " not found"));

    String auditDateStr =
        rowMap.containsKey("fromDate") && rowMap.get("fromDate") != null
            ? String.valueOf(rowMap.get("fromDate")).trim()
            : rowMap.get("auditDate") != null ? String.valueOf(rowMap.get("auditDate")).trim() : "";
    LocalDate newDate = !auditDateStr.isBlank() ? parseAnyDate(auditDateStr) : null;
    if ((rowMap.containsKey("fromDate") || rowMap.containsKey("auditDate"))
        && !auditDateStr.isBlank()
        && newDate == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Invalid audit date format: " + auditDateStr);
    }
    if (rowMap.containsKey("toDate") || rowMap.containsKey("endDate")) {
      String endDateStr =
          rowMap.containsKey("toDate") && rowMap.get("toDate") != null
              ? String.valueOf(rowMap.get("toDate")).trim()
              : rowMap.get("endDate") != null ? String.valueOf(rowMap.get("endDate")).trim() : "";
      if (!endDateStr.isBlank()) {
        LocalDate parsedEndDate = parseAnyDate(endDateStr);
        if (parsedEndDate == null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Invalid end date format: " + endDateStr);
        }
        LocalDate effectiveStartDate =
            (rowMap.containsKey("fromDate") || rowMap.containsKey("auditDate"))
                ? newDate
                : audit.getScheduledDate();
        if (effectiveStartDate == null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "To date cannot be provided without From date");
        }
        if (parsedEndDate.isBefore(effectiveStartDate)) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "To date cannot be earlier than From date");
        }
      }
    }
    LocalDate previousDate = audit.getScheduledDate();
    boolean hasDateKey = rowMap.containsKey("fromDate") || rowMap.containsKey("auditDate");
    boolean isDateChanged = hasDateKey && previousDate != null && !Objects.equals(newDate, previousDate);
    boolean wasCompleted =
        "completed".equalsIgnoreCase(audit.getStatus()) || audit.getCompleted() != null;

    String updateNote =
        rowMap.get("updateNote") != null ? String.valueOf(rowMap.get("updateNote")).trim() : "";

    if (isDateChanged && updateNote.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Update note required when changing audit date");
    }
    if (wasCompleted && updateNote.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Update note required for updating completed audits");
    }

    boolean isOyoAudit = audit.getHotel() != null;

    // Validation rules
    if (!isOyoAudit && rowMap.containsKey("brand") && rowMap.get("brand") != null && !String.valueOf(rowMap.get("brand")).isBlank()) {
      String brandStr = String.valueOf(rowMap.get("brand")).trim();
      String clientStr =
          rowMap.containsKey("client") && rowMap.get("client") != null
              ? String.valueOf(rowMap.get("client")).trim()
              : null;
      resolveRetailBrandForUpdate(audit, brandStr, clientStr);
    }

    if (rowMap.containsKey("proformaNum")) {
      String proformaNumRaw = String.valueOf(rowMap.get("proformaNum")).trim();
      ProformaInvoice existingPi = audit.getProforma();
      String currentPiNum = existingPi != null && existingPi.getNumber() != null ? existingPi.getNumber().trim() : "";
      if (!proformaNumRaw.isBlank() && !proformaNumRaw.equalsIgnoreCase(currentPiNum)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Changing PI number is disallowed");
      }
    }
    if (rowMap.containsKey("proformaAmount")) {
      String amtRaw = String.valueOf(rowMap.get("proformaAmount")).trim();
      ProformaInvoice existingPi = audit.getProforma();
      if (!amtRaw.isBlank() && existingPi != null && existingPi.getAmount() != null) {
        try {
          int enteredAmt = Integer.parseInt(amtRaw.replace(",", "").replace(".0", "").trim());
          if (enteredAmt != existingPi.getAmount()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Changing PI amount is disallowed");
          }
        } catch (NumberFormatException ignored) {}
      }
    }

    if (rowMap.containsKey("city")) {
      String cityStr = String.valueOf(rowMap.get("city")).trim();
      if (!cityStr.isBlank() && cityRepo.findFirstByNameIgnoreCase(cityStr).isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "City '" + cityStr + "' not found in database");
      }
    }

    if (rowMap.containsKey("isMetro")) {
      parseMetroPayloadValue(rowMap.get("isMetro"), true);
    }

    if (!isOyoAudit && rowMap.containsKey("gstin")) {
      String gstinStr =
          rowMap.get("gstin") != null ? String.valueOf(rowMap.get("gstin")).trim() : "";
      if (gstinStr.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "GSTIN is required");
      }
    }

    if (rowMap.containsKey("type")) {
      String typeStr =
          rowMap.get("type") != null ? String.valueOf(rowMap.get("type")).trim() : "";
      if (!typeStr.isBlank() && StoreService.parseStoreType(typeStr) == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Store type '" + typeStr + "' is invalid. Must be Store, Distributor, or Warehouse");
      }
    }

    String currentUserName = SecurityUtils.getCurrentUserEmail().orElse("Project Manager");
    String currentUserEmail = SecurityUtils.getCurrentUserEmail().orElse(null);

    SingleAuditUpdateResult res = applyAuditUpdate(audit, rowMap, currentUserName, currentUserEmail);

    return Map.of(
        "success", true,
        "auditId", audit.getId(),
        "rescheduled", res.rescheduled(),
        "postCompletionChangeLogged", res.postCompletionChangeLogged(),
        "unassignedAuditorCount", res.unassignedCount());
  }

  private Brand resolveRetailBrandForUpdate(
      Audit audit, String brandStr, String optionalClientStr) {
    String trimmedBrand = brandStr.trim();
    List<Brand> matchedBrands = brandRepo.findByNameIgnoreCase(trimmedBrand);
    if (matchedBrands.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Brand '"
              + trimmedBrand
              + "' does not exist. Please create it under your client in the Client Directory first.");
    }

    List<Brand> candidates = matchedBrands;
    if (SecurityUtils.isCurrentUserPm()) {
      String pmEmail = SecurityUtils.getCurrentUserEmail().orElse("");
      candidates =
          matchedBrands.stream()
              .filter(
                  b ->
                      b.getClient() != null
                          && b.getClient().getId() != null
                          && clientRepo.isClientManagedOrCreatedByPm(b.getClient().getId(), pmEmail))
              .toList();
      if (candidates.isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Brand '"
                + trimmedBrand
                + "' does not belong to any client managed by you.");
      }
    }

    Brand resolved = null;
    if (optionalClientStr != null && !optionalClientStr.isBlank()) {
      String targetClientName = optionalClientStr.trim();
      resolved =
          candidates.stream()
              .filter(
                  b ->
                      b.getClient() != null
                          && b.getClient().getName() != null
                          && b.getClient().getName().trim().equalsIgnoreCase(targetClientName))
              .findFirst()
              .orElse(null);
    }
    if (resolved == null
        && audit != null
        && audit.getStore() != null
        && audit.getStore().getBrand() != null
        && audit.getStore().getBrand().getClient() != null) {
      Long currentClientId = audit.getStore().getBrand().getClient().getId();
      if (currentClientId != null) {
        resolved =
            candidates.stream()
                .filter(b -> b.getClient() != null && currentClientId.equals(b.getClient().getId()))
                .findFirst()
                .orElse(null);
      }
    }
    if (resolved == null) {
      resolved = candidates.get(0);
    }

    ProjectManager auditPm =
        audit != null && audit.getProforma() != null ? audit.getProforma().getProjectManager() : null;
    if (auditPm != null
        && resolved.getClient() != null
        && resolved.getClient().getId() != null) {
      List<ProjectManager> otherPms =
          clientRepo.findOtherManagingPmsForClient(resolved.getClient().getId(), auditPm.getId());
      if (!otherPms.isEmpty()) {
        ProjectManager otherPm = otherPms.get(0);
        String otherName =
            otherPm.getName() != null && !otherPm.getName().isBlank()
                ? otherPm.getName()
                : otherPm.getEmail();
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Client '"
                + resolved.getClient().getName()
                + "' is already managed by another project manager ("
                + otherName
                + "). Two PMs cannot manage retail audits for the same client.");
      }
    }

    return resolved;
  }

  public SingleAuditUpdateResult applyAuditUpdate(
      Audit audit,
      Map<String, Object> rowMap,
      String currentUserName,
      String currentUserEmail) {
    String updateNote =
        rowMap.get("updateNote") != null ? String.valueOf(rowMap.get("updateNote")).trim() : "";
    boolean wasCompleted =
        "completed".equalsIgnoreCase(audit.getStatus()) || audit.getCompleted() != null;
    Map<String, Object> oldValuesSnapshot = wasCompleted ? captureAuditSnapshot(audit) : null;

    boolean rescheduled = false;
    int unassignedCount = 0;

    // 1. Audit Date change
    if (rowMap.containsKey("fromDate") || rowMap.containsKey("auditDate")) {
      String auditDateStr =
          rowMap.containsKey("fromDate") && rowMap.get("fromDate") != null
              ? String.valueOf(rowMap.get("fromDate")).trim()
              : rowMap.containsKey("auditDate") && rowMap.get("auditDate") != null
                  ? String.valueOf(rowMap.get("auditDate")).trim()
                  : "";
      LocalDate newDate = !auditDateStr.isBlank() ? parseAnyDate(auditDateStr) : null;
      LocalDate previousDate = audit.getScheduledDate();
      if (!Objects.equals(newDate, previousDate)) {
        if (newDate != null && previousDate != null) {
          AuditRescheduling rescheduling = new AuditRescheduling();
          rescheduling.setAudit(audit);
          rescheduling.setPreviousDate(previousDate);
          rescheduling.setNewDate(newDate);
          rescheduling.setReason(updateNote);
          rescheduling.setRescheduledByName(currentUserName);
          rescheduling.setRescheduledByEmail(currentUserEmail);
          rescheduling.setRescheduledAt(LocalDateTime.now());
          auditReschedulingRepo.save(rescheduling);
          rescheduled = true;
        }
        audit.setScheduledDate(newDate);
      }
    }

    if (rowMap.containsKey("toDate") || rowMap.containsKey("endDate")) {
      String toDateStr =
          rowMap.containsKey("toDate") && rowMap.get("toDate") != null
              ? String.valueOf(rowMap.get("toDate")).trim()
              : rowMap.get("endDate") != null ? String.valueOf(rowMap.get("endDate")).trim() : "";
      LocalDate newEndDate = !toDateStr.isBlank() ? parseAnyDate(toDateStr) : null;
      if (newEndDate != null && audit.getScheduledDate() == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "To date cannot be provided without From date");
      }
      if (newEndDate != null
          && audit.getScheduledDate() != null
          && newEndDate.isBefore(audit.getScheduledDate())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "To date cannot be earlier than From date");
      }
      audit.setEndDate(newEndDate);
    } else if (audit.getScheduledDate() == null) {
      audit.setEndDate(null);
    } else if (audit.getEndDate() != null && audit.getEndDate().isBefore(audit.getScheduledDate())) {
      audit.setEndDate(audit.getScheduledDate());
    }

    // 2. Times, SOH, Stock Value, Commercial, Note
    if (rowMap.containsKey("fromTime")) {
      String fromTimeStr =
          rowMap.get("fromTime") != null ? String.valueOf(rowMap.get("fromTime")).trim() : "";
      audit.setTimeFrom(!fromTimeStr.isBlank() ? parseAnyTime(fromTimeStr) : null);
    }
    if (rowMap.containsKey("toTime")) {
      String toTimeStr =
          rowMap.get("toTime") != null ? String.valueOf(rowMap.get("toTime")).trim() : "";
      audit.setTimeTo(!toTimeStr.isBlank() ? parseAnyTime(toTimeStr) : null);
    }

    if (rowMap.containsKey("soh")) {
      String sohStr =
          rowMap.get("soh") != null ? String.valueOf(rowMap.get("soh")).trim() : "";
      if (!sohStr.isBlank()) {
        try {
          audit.setStockQty(
              Integer.parseInt(sohStr.replace(",", "").replace(".0", "").trim()));
        } catch (NumberFormatException ignored) {
        }
      } else {
        audit.setStockQty(null);
      }
    }

    if (rowMap.containsKey("stockValue")) {
      String stockValueStr =
          rowMap.get("stockValue") != null
              ? String.valueOf(rowMap.get("stockValue")).trim()
              : "";
      if (!stockValueStr.isBlank()) {
        try {
          audit.setStockValue(
              Integer.parseInt(stockValueStr.replace(",", "").replace(".0", "").trim()));
        } catch (NumberFormatException ignored) {
        }
      } else {
        audit.setStockValue(null);
      }
    }

    if (rowMap.containsKey("note")) {
      String noteStr =
          rowMap.get("note") != null ? String.valueOf(rowMap.get("note")).trim() : "";
      if (!noteStr.isBlank()) {
        audit.setNote(noteStr.trim());
      }
    }

    if (rowMap.containsKey("isMetro")) {
      Boolean parsedMetro = parseMetroPayloadValue(rowMap.get("isMetro"), false);
      if (parsedMetro != null) {
        audit.setIsMetro(parsedMetro);
      }
    }

    // 3. Store / Hotel, Client, Brand, City, Type, Shift, Stockist
    Store store = audit.getStore();
    if (store != null) {
      if (rowMap.containsKey("partyCode")) {
        String partyCode =
            rowMap.get("partyCode") != null
                ? String.valueOf(rowMap.get("partyCode")).trim()
                : "";
        if (!partyCode.isBlank()) store.setCode(partyCode.trim());
      }

      if (rowMap.containsKey("partyName")) {
        String partyName =
            rowMap.get("partyName") != null
                ? String.valueOf(rowMap.get("partyName")).trim()
                : "";
        if (!partyName.isBlank()) store.setName(partyName.trim());
      }

      if (rowMap.containsKey("phone")) {
        String phone =
            rowMap.get("phone") != null ? String.valueOf(rowMap.get("phone")).trim() : "";
        store.setPhoneNum(phone.isEmpty() ? null : phone);
      }

      if (rowMap.containsKey("email")) {
        String email =
            rowMap.get("email") != null ? String.valueOf(rowMap.get("email")).trim() : "";
        store.setEmail(email.isEmpty() ? null : email);
      }

      if (rowMap.containsKey("gstin")) {
        String gstin =
            rowMap.get("gstin") != null ? String.valueOf(rowMap.get("gstin")).trim() : "";
        if (!gstin.isBlank()) store.setGstin(gstin.toUpperCase(Locale.ROOT));
      }

      if (rowMap.containsKey("address")) {
        String address =
            rowMap.get("address") != null ? String.valueOf(rowMap.get("address")).trim() : "";
        if (!address.isBlank()) store.setAddress(address.trim());
      }

      if (rowMap.containsKey("shift")) {
        String shiftStr =
            rowMap.get("shift") != null ? String.valueOf(rowMap.get("shift")).trim() : "";
        if (!shiftStr.isBlank()) {
          Shift ss = parseShift(shiftStr);
          if (ss != null) store.setShift(ss);
        }
      }

      if (rowMap.containsKey("type")) {
        String typeStr =
            rowMap.get("type") != null ? String.valueOf(rowMap.get("type")).trim() : "";
        if (!typeStr.isBlank()) {
          StoreType st = StoreService.parseStoreType(typeStr);
          if (st != null) {
            store.setStoreType(st);
          }
        }
      }

      if (rowMap.containsKey("stockistType")) {
        String stockistStr =
            rowMap.get("stockistType") != null
                ? String.valueOf(rowMap.get("stockistType")).trim()
                : "";
        if (!stockistStr.isBlank()) {
          store.setStockistType(parseStockistType(stockistStr));
        }
      }

      if (rowMap.containsKey("city")) {
        String cityStr =
            rowMap.get("city") != null ? String.valueOf(rowMap.get("city")).trim() : "";
        if (!cityStr.isBlank()) {
          cityRepo.findFirstByNameIgnoreCase(cityStr.trim()).ifPresent(store::setCity);
        }
      }

      // Client and Brand
      String brandStr =
          rowMap.get("brand") != null ? String.valueOf(rowMap.get("brand")).trim() : "";

      if (!brandStr.isBlank()) {
        String clientStr =
            rowMap.get("client") != null ? String.valueOf(rowMap.get("client")).trim() : null;
        Brand brand = resolveRetailBrandForUpdate(audit, brandStr, clientStr);
        store.setBrand(brand);
      }
      storeRepo.save(store);
    }

    Hotel hotel = audit.getHotel();
    if (hotel != null) {
      if (rowMap.containsKey("partyCode")) {
        String partyCode =
            rowMap.get("partyCode") != null
                ? String.valueOf(rowMap.get("partyCode")).trim()
                : "";
        if (!partyCode.isBlank()) hotel.setCode(partyCode.trim());
      }

      if (rowMap.containsKey("partyName")) {
        String partyName =
            rowMap.get("partyName") != null
                ? String.valueOf(rowMap.get("partyName")).trim()
                : "";
        if (!partyName.isBlank()) hotel.setOyoName(partyName.trim());
      }

      if (rowMap.containsKey("hotelName")) {
        String hn = rowMap.get("hotelName") != null ? String.valueOf(rowMap.get("hotelName")).trim() : "";
        hotel.setName(hn.isEmpty() ? null : hn);
      }

      if (rowMap.containsKey("operator")) {
        String op = rowMap.get("operator") != null ? String.valueOf(rowMap.get("operator")).trim() : "";
        hotel.setOperator(op.isEmpty() ? null : op);
      }

      if (rowMap.containsKey("totalRooms")) {
        String tr = rowMap.get("totalRooms") != null ? String.valueOf(rowMap.get("totalRooms")).trim() : "";
        if (!tr.isBlank() && !tr.equalsIgnoreCase("null") && !tr.equalsIgnoreCase("n/a") && !tr.equalsIgnoreCase("-")) {
          try {
            hotel.setRoomCnt(Integer.parseInt(tr.replaceAll("[^0-9]", "")));
          } catch (NumberFormatException ignored) {}
        } else {
          hotel.setRoomCnt(null);
        }
      }

      if (rowMap.containsKey("phone")) {
        String phone =
            rowMap.get("phone") != null ? String.valueOf(rowMap.get("phone")).trim() : "";
        hotel.setPhone(phone.isEmpty() ? null : phone);
      }

      Address addr = hotel.getAddress();
      if (addr == null) {
        addr = new Address();
        hotel.setAddress(addr);
      }

      if (rowMap.containsKey("cluster")) {
        String cl = rowMap.get("cluster") != null ? String.valueOf(rowMap.get("cluster")).trim() : "";
        addr.setCluster(cl.isEmpty() ? null : cl);
      }

      if (rowMap.containsKey("hub")) {
        String hub = rowMap.get("hub") != null ? String.valueOf(rowMap.get("hub")).trim() : "";
        if (!hub.isBlank()) addr.setHub(hub);
      }

      if (rowMap.containsKey("landmark")) {
        String lm = rowMap.get("landmark") != null ? String.valueOf(rowMap.get("landmark")).trim() : "";
        addr.setLandmark(lm.isEmpty() ? null : lm);
      }

      if (rowMap.containsKey("pin")) {
        String pin = rowMap.get("pin") != null ? String.valueOf(rowMap.get("pin")).trim() : "";
        addr.setPin(pin.isEmpty() ? null : pin);
      }

      if (rowMap.containsKey("mapLink")) {
        String ml = rowMap.get("mapLink") != null ? String.valueOf(rowMap.get("mapLink")).trim() : "";
        addr.setMapLink(ml.isEmpty() ? null : ml);
      }

      if (rowMap.containsKey("address")) {
        String address =
            rowMap.get("address") != null ? String.valueOf(rowMap.get("address")).trim() : "";
        if (!address.isBlank()) addr.setFullAddress(address.trim());
      }

      if (rowMap.containsKey("city")) {
        String cityStr =
            rowMap.get("city") != null ? String.valueOf(rowMap.get("city")).trim() : "";
        if (!cityStr.isBlank()) {
          cityRepo.findFirstByNameIgnoreCase(cityStr.trim()).ifPresent(addr::setCity);
        }
      }

      addressRepo.save(addr);
      hotelRepo.save(hotel);
    }

    boolean assignmentFieldsTouched = false;
    boolean auditorsAssigned = false;

    // 4. Internal Auditor Assignment Update
    if (rowMap.containsKey("internalTeam")) {
      assignmentFieldsTouched = true;
      List<String> newAuditorNames = splitCommaSeparated(rowMap.get("internalTeam"));
      List<com.adjectus.auditops.internalauditor.InternalAuditor> allInternalAuditors =
          internalAuditorRepo.findAll();
      List<com.adjectus.auditops.internalauditor.InternalAuditor> newAuditors = new ArrayList<>();
      Set<Long> seenNewIds = new HashSet<>();
      for (String an : newAuditorNames) {
        allInternalAuditors.stream()
            .filter(ia -> ia.getName() != null && ia.getName().trim().equalsIgnoreCase(an.trim()))
            .findFirst()
            .ifPresent(ia -> {
              if (seenNewIds.add(ia.getId())) {
                newAuditors.add(ia);
              }
            });
      }

      // Query existing assignments from repository directly
      List<AssignedEmployee> existingEmps = assignedEmpRepo.findByAuditIn(List.of(audit));

      // Check for removed assignments
      Set<Long> newEmpIds = seenNewIds;
      for (AssignedEmployee ae : existingEmps) {
        if (ae.getEmployee() != null && !newEmpIds.contains(ae.getEmployee().getId())) {
          // Employee was unassigned! Record in AuditUnassignedAuditor
          Optional<AuditUnassignedAuditor> existingUnassigned =
              unassignedAuditorRepo.findByAuditIdAndEmployeeId(
                  audit.getId(), ae.getEmployee().getId());
          if (existingUnassigned.isEmpty()) {
            AuditUnassignedAuditor ua = new AuditUnassignedAuditor();
            ua.setAudit(audit);
            ua.setEmployee(ae.getEmployee());
            ua.setUnassignedByName(currentUserName);
            ua.setUnassignedByEmail(currentUserEmail);
            ua.setUnassignedAt(LocalDateTime.now());
            unassignedAuditorRepo.save(ua);
            unassignedCount++;
          }
          assignedEmpRepo.delete(ae);
        }
      }
      assignedEmpRepo.flush();

      // Add newly assigned employees
      Set<Long> currentEmpIds =
          existingEmps.stream()
              .filter(ae -> ae.getEmployee() != null && newEmpIds.contains(ae.getEmployee().getId()))
              .map(ae -> ae.getEmployee().getId())
              .collect(Collectors.toSet());
      for (com.adjectus.auditops.internalauditor.InternalAuditor emp : newAuditors) {
        if (!currentEmpIds.contains(emp.getId())) {
          AssignedEmployee newAe = new AssignedEmployee(null, audit, emp);
          assignedEmpRepo.save(newAe);
          currentEmpIds.add(emp.getId());
          auditorsAssigned = true;
        }
      }
      assignedEmpRepo.flush();
    }

    // 5. Vendor & Vendor Agent Updates
    if (rowMap.containsKey("vendor") || rowMap.containsKey("vendorAgents") || rowMap.containsKey("vendorIds")) {
      assignmentFieldsTouched = true;
      List<Long> vendorIds = extractLongList(rowMap.get("vendorIds"));
      List<Long> varIds = extractLongList(rowMap.get("variableIds"));

      assignedAgentRepo.deleteByAudit(audit);

      if (!vendorIds.isEmpty()) {
        for (Long varId : varIds) {
          Optional<Variable> matchedVarOpt = variableRepo.findById(varId);
          if (matchedVarOpt.isPresent()) {
            AssignedAgent avar = new AssignedAgent(null, audit, matchedVarOpt.get());
            assignedAgentRepo.save(avar);
            auditorsAssigned = true;
          }
        }
      } else {
        List<String> vendorNames = splitCommaSeparated(rowMap.get("vendor"));
        List<String> vendorPhones = splitCommaSeparated(rowMap.get("vendorPhone"));
        List<String> vendorFees = splitCommaSeparated(rowMap.get("vendorFee"));
        List<String> agentNames = splitCommaSeparated(rowMap.get("vendorAgents"));
        List<String> agentPhones = splitCommaSeparated(rowMap.get("vendorAgentPhone"));

        if (!vendorNames.isEmpty()) {
          List<Vendor> resolvedVendors = new ArrayList<>();
          for (int vi = 0; vi < vendorNames.size(); vi++) {
            String vn = vendorNames.get(vi);
            String vp = vi < vendorPhones.size() ? vendorPhones.get(vi) : null;
            Integer fee = null;
            if (vi < vendorFees.size()) {
              try {
                fee = Integer.parseInt(vendorFees.get(vi).replace(",", "").trim());
              } catch (Exception ignored) {
              }
            }

            Integer dayFee = null;
            Integer nightFee = null;
            if (rowMap.containsKey("vendorDayFee") || rowMap.containsKey("vendorNightFee")) {
              List<String> dFees = splitCommaSeparated(rowMap.get("vendorDayFee"));
              List<String> nFees = splitCommaSeparated(rowMap.get("vendorNightFee"));
              if (vi < dFees.size()) {
                try {
                  dayFee = Integer.parseInt(dFees.get(vi).replace(",", "").trim());
                } catch (Exception ignored) {
                }
              }
              if (vi < nFees.size()) {
                try {
                  nightFee = Integer.parseInt(nFees.get(vi).replace(",", "").trim());
                } catch (Exception ignored) {
                }
              }
            } else if (fee != null) {
              dayFee = fee;
            }
            boolean isNight = audit.getStore() != null && audit.getStore().getShift() == Shift.NIGHT_SHIFT;
            Integer shiftFee = isNight
                ? (nightFee != null ? nightFee : (dayFee != null ? dayFee : fee))
                : (dayFee != null ? dayFee : (fee != null ? fee : nightFee));

            Vendor matchedVendor = findMatchingVendor(vn, vp);
            if (matchedVendor == null) {
              matchedVendor = new Vendor();
              matchedVendor.setName(vn);
              matchedVendor.setPhoneNum(
                  vp != null && !vp.isBlank() ? normalizePhone(vp) : null);
              matchedVendor.setDayFee(dayFee);
              matchedVendor.setNightFee(nightFee);
              matchedVendor.setFee(shiftFee);
              matchedVendor = vendorRepo.save(matchedVendor);
            }
            resolvedVendors.add(matchedVendor);
          }

          // Vendor Agents
          if (!resolvedVendors.isEmpty()) {
            for (int ai = 0; ai < agentNames.size(); ai++) {
              String an = agentNames.get(ai);
              String ap = ai < agentPhones.size() ? agentPhones.get(ai) : null;
              Vendor primaryVendor = resolvedVendors.get(0);

              Variable matchedVar = findMatchingVariable(an, ap, primaryVendor.getId());
              if (matchedVar == null) {
                matchedVar = new Variable();
                matchedVar.setName(an);
                matchedVar.setPhoneNum(
                    ap != null && !ap.isBlank() ? normalizePhone(ap) : null);
                matchedVar.setVendor(primaryVendor);
                matchedVar = variableRepo.save(matchedVar);
              }
              AssignedAgent avar = new AssignedAgent(null, audit, matchedVar);
              assignedAgentRepo.save(avar);
              auditorsAssigned = true;
            }
          }
        }
      }
      assignedAgentRepo.flush();
    }

    // 6. Freelancers
    if (rowMap.containsKey("freelancers") || rowMap.containsKey("freelancerIds")) {
      assignmentFieldsTouched = true;
      List<Long> flIds = extractLongList(rowMap.get("freelancerIds"));

      assignedFreelancerRepo.deleteByAudit(audit);

      if (!flIds.isEmpty()) {
        for (Long flId : flIds) {
          Optional<Freelancer> matchedFlOpt = freelancerRepo.findById(flId);
          if (matchedFlOpt.isPresent()) {
            Freelancer fl = matchedFlOpt.get();
            AssignedFreelancer af = new AssignedFreelancer(null, audit, fl);
            af.setFee(fl.getFee() != null ? fl.getFee() : 0);
            assignedFreelancerRepo.save(af);
            auditorsAssigned = true;
          }
        }
      } else {
        List<String> flNames = splitCommaSeparated(rowMap.get("freelancers"));
        List<String> flPhones = splitCommaSeparated(rowMap.get("freelancerPhone"));
        List<String> flFees = splitCommaSeparated(rowMap.get("freelancerFee"));

        if (!flNames.isEmpty()) {
          for (int fi = 0; fi < flNames.size(); fi++) {
            String fn = flNames.get(fi);
            String fp = fi < flPhones.size() ? flPhones.get(fi) : null;
            Integer fee = null;
            if (fi < flFees.size()) {
              try {
                fee = Integer.parseInt(flFees.get(fi).replace(",", "").trim());
              } catch (Exception ignored) {
              }
            }

            Freelancer matchedFl = findMatchingFreelancer(fn, fp);
            if (matchedFl == null) {
              matchedFl = new Freelancer();
              matchedFl.setName(fn);
              matchedFl.setPhoneNum(
                  fp != null && !fp.isBlank() ? normalizePhone(fp) : "0000000000");
              matchedFl.setFee(fee != null ? fee : 0);
              matchedFl = freelancerRepo.save(matchedFl);
            }
            AssignedFreelancer af = new AssignedFreelancer(null, audit, matchedFl);
            af.setFee(fee != null ? fee : 0);
            assignedFreelancerRepo.save(af);
            auditorsAssigned = true;
          }
        }
      }
      assignedFreelancerRepo.flush();
    }

    if (assignmentFieldsTouched) {
      boolean hasAnyAssignedAuditor =
          !assignedEmpRepo.findByAuditIn(List.of(audit)).isEmpty()
              || !assignedAgentRepo.findByAuditIn(List.of(audit)).isEmpty()
              || !assignedFreelancerRepo.findByAuditIn(List.of(audit)).isEmpty();
      if (!hasAnyAssignedAuditor) {
        audit.setAssignedAt(null);
      } else if (auditorsAssigned || audit.getAssignedAt() == null) {
        audit.setAssignedAt(LocalDateTime.now());
      }
    }

    if (audit.getCompleted() == null && audit.getCancelled() == null) {
      AuditScheduleOverlapHelper.fromAudit(audit)
          .ifPresent(
              targetWindow -> {
                List<InternalAuditor> finalEmps =
                    assignedEmpRepo.findByAuditIn(List.of(audit)).stream()
                        .map(AssignedEmployee::getEmployee)
                        .filter(Objects::nonNull)
                        .toList();
                List<Variable> finalVars =
                    assignedAgentRepo.findByAuditIn(List.of(audit)).stream()
                        .map(AssignedAgent::getVariable)
                        .filter(Objects::nonNull)
                        .toList();
                List<Freelancer> finalFls =
                    assignedFreelancerRepo.findByAuditIn(List.of(audit)).stream()
                        .map(AssignedFreelancer::getFreelancer)
                        .filter(Objects::nonNull)
                        .toList();
                if (!finalEmps.isEmpty() || !finalVars.isEmpty() || !finalFls.isEmpty()) {
                  Set<Long> excluded = audit.getId() != null ? Set.of(audit.getId()) : Set.of();
                  AuditScheduleOverlapHelper.AssignmentIndex overlapIndex =
                      AuditScheduleOverlapHelper.AssignmentIndex.load(
                          assignedEmpRepo,
                          assignedAgentRepo,
                          assignedFreelancerRepo,
                          excluded);
                  AuditScheduleOverlapHelper.findFirstConflict(
                          overlapIndex, targetWindow, excluded, finalEmps, finalVars, finalFls)
                      .ifPresent(
                          msg -> {
                            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
                          });
                }
              });
    }

    auditRepo.save(audit);

    // 7. If was completed: compare before & after and record in audit_post_completion_changes
    boolean postCompletionChangeLogged = false;
    if (wasCompleted) {
      Map<String, Object> newValuesSnapshot = captureAuditSnapshot(audit);
      Map<String, Object> changedOld = new LinkedHashMap<>();
      Map<String, Object> changedNew = new LinkedHashMap<>();
      List<String> changedFieldNames = new ArrayList<>();

      for (Map.Entry<String, Object> entry : oldValuesSnapshot.entrySet()) {
        String key = entry.getKey();
        Object oldVal = entry.getValue();
        Object newVal = newValuesSnapshot.get(key);
        if (!areValuesEqual(oldVal, newVal)) {
          changedOld.put(key, oldVal);
          changedNew.put(key, newVal);
          changedFieldNames.add(key);
        }
      }

      if (!changedFieldNames.isEmpty()) {
        AuditPostCompletionChange change = new AuditPostCompletionChange();
        change.setAudit(audit);
        change.setUpdatedByName(currentUserName);
        change.setUpdatedByEmail(currentUserEmail);
        change.setUpdateNote(updateNote);
        change.setChangedAt(LocalDateTime.now());
        try {
          change.setOldValuesJson(objectMapper.writeValueAsString(changedOld));
          change.setNewValuesJson(objectMapper.writeValueAsString(changedNew));
        } catch (Exception e) {
          change.setOldValuesJson("{}");
          change.setNewValuesJson("{}");
        }
        change.setChangedFieldsSummary(String.join(", ", changedFieldNames));
        postCompletionChangeRepo.save(change);
        postCompletionChangeLogged = true;
      }
    }

    return new SingleAuditUpdateResult(rescheduled, postCompletionChangeLogged, unassignedCount);
  }

  public Page<AuditPostCompletionChange> getPostCompletionChanges(Pageable pageable) {
    return postCompletionChangeRepo.findAllOrderByChangedAtDesc(pageable);
  }

  public Page<Audit> getUnassignedAuditsForCurrentAuditor(Pageable pageable) {
    String email = SecurityUtils.getCurrentUserEmail().orElse(null);
    if (email == null) {
      return Page.empty(pageable);
    }
    Employee emp = internalAuditorRepo.findByEmailIgnoreCase(email).orElse(null);
    if (emp == null) {
      return Page.empty(pageable);
    }
    return unassignedAuditorRepo.findUnassignedAuditsForEmployee(emp.getId(), pageable);
  }

  // --- Helpers for matching, normalization, and parsing ---

  /**
   * Validates and normalizes the Metro/Non-Metro cell during bulk update preview.
   */
  private void validateMetroField(
      String metroRaw,
      int dataRowIndex,
      int displayRowNum,
      Map<String, Object> rowMap,
      Map<String, String> rowErrors,
      List<AuditCellError> cellErrors) {
    String trimmed = metroRaw != null ? metroRaw.trim() : "";
    if (trimmed.isBlank()) {
      rowMap.put("isMetro", "");
      String msg = "Metro/Non-Metro classification is required ('Metro' or 'Non-Metro')";
      rowErrors.put("isMetro", msg);
      cellErrors.add(
          new AuditCellError(
              dataRowIndex, displayRowNum, "isMetro", "Metro/Non-Metro*", msg, ""));
      return;
    }
    try {
      Boolean parsed = Audit.parseMetroLabel(trimmed);
      rowMap.put("isMetro", Audit.formatMetroLabel(parsed));
    } catch (IllegalArgumentException ex) {
      rowMap.put("isMetro", trimmed);
      rowErrors.put("isMetro", ex.getMessage());
      cellErrors.add(
          new AuditCellError(
              dataRowIndex,
              displayRowNum,
              "isMetro",
              "Metro/Non-Metro*",
              ex.getMessage(),
              trimmed));
    }
  }

  /**
   * Parses a boolean or label payload value for {@code isMetro}.
   */
  private Boolean parseMetroPayloadValue(Object rawVal, boolean required) {
    if (rawVal == null) {
      if (required) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Metro/Non-Metro classification is required");
      }
      return null;
    }
    if (rawVal instanceof Boolean boolVal) {
      return boolVal;
    }
    String rawStr = String.valueOf(rawVal).trim();
    if (rawStr.isBlank()) {
      if (required) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Metro/Non-Metro classification is required");
      }
      return null;
    }
    if ("true".equalsIgnoreCase(rawStr)) {
      return Boolean.TRUE;
    }
    if ("false".equalsIgnoreCase(rawStr)) {
      return Boolean.FALSE;
    }
    try {
      return Audit.parseMetroLabel(rawStr);
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
  }

  private Map<String, Object> captureAuditSnapshot(Audit a) {
    Map<String, Object> m = new LinkedHashMap<>();
    Store s = a.getStore();
    Hotel h = a.getHotel();
    Address addr = h != null ? h.getAddress() : null;
    Brand b = s != null ? s.getBrand() : null;
    City effectiveCity = a.getEffectiveCity();

    m.put("Party Code", a.getEffectiveLocationCode() != null ? a.getEffectiveLocationCode() : "-");
    m.put("Party Name", a.getEffectiveLocationName() != null ? a.getEffectiveLocationName() : "-");
    m.put("Audit Date", a.getScheduledDate() != null ? a.getScheduledDate().toString() : "-");
    m.put("End Date", a.getEndDate() != null ? a.getEndDate().toString() : "-");
    m.put("From Time", a.getTimeFrom() != null ? a.getTimeFrom().toString() : "-");
    m.put("To Time", a.getTimeTo() != null ? a.getTimeTo().toString() : "-");
    m.put("Brand", h != null ? "Oyo" : (b != null ? b.getName() : "-"));
    m.put("City", effectiveCity != null ? effectiveCity.getName() : "-");
    m.put("Metro/Non-Metro", Audit.formatMetroLabel(a.getIsMetro()));
    m.put("GSTIN", s != null && s.getGstin() != null ? s.getGstin() : "-");
    m.put("Shift", s != null && s.getShift() != null ? s.getShift().name() : "-");
    m.put("Type", s != null && s.getStoreType() != null ? StoreService.formatStoreType(s.getStoreType()) : "-");
    m.put("Address", a.getEffectiveAddressText() != null ? a.getEffectiveAddressText() : "-");
    m.put("Phone", a.getEffectivePhoneNum() != null ? a.getEffectivePhoneNum() : "-");
    m.put("Email", s != null && s.getEmail() != null ? s.getEmail() : "-");
    com.adjectus.auditops.brand.Commercial effectiveComm = a.getEffectiveCommercial();
    String derivedCommercial =
        (effectiveComm != null && effectiveComm.getCommercialType() != null)
            ? effectiveComm.getCommercialType()
            : "-";
    m.put("Commercial", derivedCommercial);
    m.put("SOH", a.getStockQty() != null ? String.valueOf(a.getStockQty()) : "-");
    m.put("Stock Value", a.getStockValue() != null ? String.valueOf(a.getStockValue()) : "-");
    m.put("Sub/Super-stockist", s != null && s.getStockistType() != null ? s.getStockistType().name() : "-");
    List<AssignedEmployee> emps = assignedEmpRepo.findByAuditIn(List.of(a));
    List<AssignedAgent> vars = assignedAgentRepo.findByAuditIn(List.of(a));
    List<AssignedFreelancer> freelancers = assignedFreelancerRepo.findByAuditIn(List.of(a));

    m.put(
        "Internal Team",
        emps.stream()
            .map(ae -> ae.getEmployee() != null ? ae.getEmployee().getName() : "")
            .filter(str -> !str.isBlank())
            .collect(Collectors.joining(", ")));
    m.put(
        "Vendor",
        vars.stream()
            .map(AssignedAgent::getVariable)
            .filter(Objects::nonNull)
            .map(Variable::getVendor)
            .filter(Objects::nonNull)
            .map(Vendor::getName)
            .distinct()
            .collect(Collectors.joining(", ")));
    m.put(
        "Vendor Agents",
        vars.stream()
            .map(av -> av.getVariable() != null ? av.getVariable().getName() : "")
            .filter(str -> !str.isBlank())
            .collect(Collectors.joining(", ")));
    m.put(
        "Freelancers",
        freelancers.stream()
            .map(af -> af.getFreelancer() != null ? af.getFreelancer().getName() : "")
            .filter(str -> !str.isBlank())
            .collect(Collectors.joining(", ")));
    if (h != null) {
      if (h.getName() != null) m.put("Hotel Name", h.getName());
      if (h.getOperator() != null) m.put("Operator", h.getOperator());
      if (h.getRoomCnt() != null) m.put("Total Rooms", String.valueOf(h.getRoomCnt()));
      if (addr != null) {
        if (addr.getCluster() != null) m.put("Cluster", addr.getCluster());
        if (addr.getHub() != null) m.put("Hub", addr.getHub());
        if (addr.getLandmark() != null) m.put("Landmark", addr.getLandmark());
        if (addr.getPin() != null) m.put("PIN", addr.getPin());
        if (addr.getMapLink() != null) m.put("Map Link", addr.getMapLink());
      }
    }
    m.put("Note", a.getNote() != null ? a.getNote() : "-");
    return m;
  }

  private boolean areValuesEqual(Object o1, Object o2) {
    if (o1 == null && o2 == null) return true;
    if (o1 == null || o2 == null) return false;
    return o1.toString().trim().equalsIgnoreCase(o2.toString().trim());
  }

  private List<InternalAuditor> resolveUpdateAuditorsForOverlap(
      List<String> auditorNames, Map<String, Employee> employeesByName) {
    List<InternalAuditor> resolved = new ArrayList<>();
    for (String an : auditorNames) {
      Employee e = employeesByName.get(an.trim().toLowerCase(Locale.ROOT));
      if (e instanceof InternalAuditor ia && ia.getId() != null) {
        resolved.add(ia);
      }
    }
    return resolved;
  }

  private List<Freelancer> resolveUpdateFreelancersForOverlap(String flRaw, String flPhoneRaw) {
    List<String> flNames = splitCommaSeparated(flRaw);
    List<String> flPhones = splitCommaSeparated(flPhoneRaw);
    List<Freelancer> resolved = new ArrayList<>();
    for (int fi = 0; fi < flNames.size(); fi++) {
      String fp = fi < flPhones.size() ? flPhones.get(fi) : null;
      Freelancer matched = findMatchingFreelancer(flNames.get(fi), fp);
      if (matched != null && matched.getId() != null) {
        resolved.add(matched);
      }
    }
    return resolved;
  }

  private List<Variable> resolveUpdateVariablesForOverlap(
      String vendorRaw,
      String vendorPhoneRaw,
      String agentRaw,
      String agentPhoneRaw,
      List<Variable> existingVariables) {
    List<String> agentNames = splitCommaSeparated(agentRaw);
    if (agentNames.isEmpty()) {
      return List.of();
    }
    List<String> agentPhones = splitCommaSeparated(agentPhoneRaw);
    List<String> vendorNames = splitCommaSeparated(vendorRaw);
    List<String> vendorPhones = splitCommaSeparated(vendorPhoneRaw);
    Vendor primaryVendor =
        vendorNames.isEmpty()
            ? null
            : findMatchingVendor(
                vendorNames.get(0), vendorPhones.isEmpty() ? null : vendorPhones.get(0));
    List<Variable> resolved = new ArrayList<>();
    for (int ai = 0; ai < agentNames.size(); ai++) {
      String an = agentNames.get(ai);
      String ap = ai < agentPhones.size() ? agentPhones.get(ai) : null;
      Variable matched =
          primaryVendor != null
              ? findMatchingVariable(an, ap, primaryVendor.getId())
              : existingVariables.stream()
                  .filter(
                      v -> v.getName() != null && v.getName().trim().equalsIgnoreCase(an.trim()))
                  .findFirst()
                  .orElse(null);
      if (matched != null && matched.getId() != null) {
        resolved.add(matched);
      }
    }
    return resolved;
  }

  private Vendor findMatchingVendor(String name, String phone) {
    String normPhone = normalizePhone(phone);
    List<Vendor> all = vendorRepo.findAll();

    for (Vendor v : all) {
      String candNorm = normalizePhone(v.getPhoneNum());
      // 1. Both name and phone match
      if (!normPhone.isBlank() && normPhone.equals(candNorm) && v.getName().trim().equalsIgnoreCase(name.trim())) {
        return v;
      }
      // 2. Phone matches and fuzzy name match or first name matches
      if (!normPhone.isBlank() && normPhone.equals(candNorm) && fuzzyNameMatch(name, v.getName())) {
        return v;
      }
    }
    // If exact name matches
    return vendorRepo.findFirstByNameIgnoreCase(name.trim()).orElse(null);
  }

  private Variable findMatchingVariable(String name, String phone, Long vendorId) {
    String normPhone = normalizePhone(phone);
    List<Variable> all = variableRepo.findByVendorId(vendorId);

    for (Variable v : all) {
      String candNorm = normalizePhone(v.getPhoneNum());
      if (!normPhone.isBlank() && normPhone.equals(candNorm) && v.getName().trim().equalsIgnoreCase(name.trim())) {
        return v;
      }
      if (!normPhone.isBlank() && normPhone.equals(candNorm) && fuzzyNameMatch(name, v.getName())) {
        return v;
      }
    }
    for (Variable v : all) {
      if (v.getName().trim().equalsIgnoreCase(name.trim())) {
        return v;
      }
    }
    return null;
  }

  private Freelancer findMatchingFreelancer(String name, String phone) {
    String normPhone = normalizePhone(phone);
    List<Freelancer> all = freelancerRepo.findAll();

    for (Freelancer f : all) {
      String candNorm = normalizePhone(f.getPhoneNum());
      if (!normPhone.isBlank() && normPhone.equals(candNorm) && f.getName().trim().equalsIgnoreCase(name.trim())) {
        return f;
      }
      if (!normPhone.isBlank() && normPhone.equals(candNorm) && fuzzyNameMatch(name, f.getName())) {
        return f;
      }
    }
    return freelancerRepo.findFirstByNameIgnoreCase(name.trim()).orElse(null);
  }

  private boolean fuzzyNameMatch(String n1, String n2) {
    if (n1 == null || n2 == null) return false;
    Set<String> words1 = extractWords(n1);
    Set<String> words2 = extractWords(n2);
    if (words1.isEmpty() || words2.isEmpty()) return false;
    long overlap = words1.stream().filter(words2::contains).count();
    return overlap > 0;
  }

  private Set<String> extractWords(String s) {
    if (s == null || s.isBlank()) return Collections.emptySet();
    return Arrays.stream(s.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
        .map(String::trim)
        .filter(w -> !w.isEmpty())
        .collect(Collectors.toSet());
  }

  private static String normalizePhone(String raw) {
    if (raw == null) return "";
    String digits = raw.replaceAll("[^0-9]", "");
    if (digits.length() >= 10) {
      return digits.substring(digits.length() - 10);
    }
    return digits;
  }

  private static List<String> splitCommaSeparated(Object raw) {
    if (raw == null) {
      return List.of();
    }
    if (raw instanceof List<?> list) {
      return list.stream()
          .filter(Objects::nonNull)
          .map(Object::toString)
          .map(String::trim)
          .filter(s -> !s.isEmpty() && !"-".equals(s) && !"n/a".equalsIgnoreCase(s))
          .toList();
    }
    String s = raw.toString().trim();
    if (s.isBlank() || "-".equals(s) || "n/a".equalsIgnoreCase(s)) {
      return List.of();
    }
    return Arrays.stream(s.split(","))
        .map(String::trim)
        .filter(str -> !str.isEmpty() && !"-".equals(str) && !"n/a".equalsIgnoreCase(str))
        .toList();
  }

  private static LocalDate parseAnyDate(String raw) {
    if (raw == null || raw.isBlank()) return null;
    String clean = raw.trim();
    String[] patterns = {"yyyy-MM-dd", "dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "yyyy/MM/dd", "dd MMM yyyy", "d MMM yyyy"};
    for (String p : patterns) {
      try {
        return LocalDate.parse(clean, DateTimeFormatter.ofPattern(p, Locale.ROOT));
      } catch (DateTimeParseException ignored) {}
    }
    return null;
  }

  private static LocalTime parseAnyTime(String raw) {
    if (raw == null || raw.isBlank()) return null;
    String clean = raw.trim().toUpperCase(Locale.ROOT);
    String[] patterns = {"HH:mm:ss", "HH:mm", "h:mm a", "hh:mm a", "H:mm"};
    for (String p : patterns) {
      try {
        return LocalTime.parse(clean, DateTimeFormatter.ofPattern(p, Locale.ROOT));
      } catch (DateTimeParseException ignored) {}
    }
    return null;
  }

  private static Shift parseShift(String raw) {
    if (raw == null || raw.isBlank()) return null;
    String clean = raw.trim().toLowerCase(Locale.ROOT);
    if (clean.contains("night")) return Shift.NIGHT_SHIFT;
    if (clean.contains("day")) return Shift.DAY_SHIFT;
    return null;
  }

  private static StockistType parseStockistType(String raw) {
    if (raw == null || raw.isBlank()) return null;
    String clean = raw.trim().toLowerCase(Locale.ROOT);
    if (clean.contains("super")) return StockistType.SUPER_STOCKIST;
    if (clean.contains("sub")) return StockistType.SUB_STOCKIST;
    return null;
  }

  private static List<Long> extractLongList(Object raw) {
    if (raw == null) return List.of();
    if (raw instanceof List<?> list) {
      return list.stream()
          .filter(Objects::nonNull)
          .map(o -> {
            try {
              return Long.parseLong(o.toString().replace(".0", "").trim());
            } catch (Exception e) {
              return null;
            }
          })
          .filter(Objects::nonNull)
          .toList();
    }
    return List.of();
  }

  private String getCellStr(Row row, int col) {
    if (col < 0 || row == null) return "";
    Cell cell = row.getCell(col);
    if (cell == null) return "";
    return dataFormatter.formatCellValue(cell).trim();
  }

  private boolean isRowEmpty(Row row) {
    if (row == null) return true;
    for (int i = 0; i < row.getLastCellNum(); i++) {
      Cell c = row.getCell(i);
      if (c != null && !dataFormatter.formatCellValue(c).trim().isEmpty()) {
        return false;
      }
    }
    return true;
  }
}
