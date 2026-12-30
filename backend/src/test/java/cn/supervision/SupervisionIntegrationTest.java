package cn.supervision;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SupervisionIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    final ObjectMapper json=new ObjectMapper();
    static final DateTimeFormatter DT=DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    String login(String u,String p) throws Exception {
        MvcResult r=mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\""+u+"\",\"password\":\""+p+"\"}"))
            .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("token").asText();
    }
    JsonNode getJson(String token,String url) throws Exception {
        MvcResult r=mvc.perform(get(url).header("Authorization","Bearer "+token))
            .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }
    JsonNode postJson(String token,String url,String body,int expect) throws Exception {
        MvcResult r=mvc.perform(post(url).header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().is(expect)).andReturn();
        String s=r.getResponse().getContentAsString();
        return s.isBlank()?json.createObjectNode():json.readTree(s);
    }
    long storeIdByName(String token,String name) throws Exception {
        for(JsonNode region:getJson(token,"/api/org/tree"))
            for(JsonNode area:region.get("areas"))
                for(JsonNode store:area.get("stores"))
                    if(name.equals(store.get("name").asText())) return store.get("id").asLong();
        throw new AssertionError("store not found "+name);
    }
    long skuId(String token,String code) throws Exception {
        for(JsonNode s:getJson(token,"/api/skus"))
            if(code.equals(s.get("code").asText())) return s.get("id").asLong();
        throw new AssertionError("sku not found "+code);
    }
    long taskId(String token,long storeId,String skuCode) throws Exception {
        JsonNode tasks=getJson(token,"/api/tasks?date="+LocalDate.now()+"&storeId="+storeId+"&size=100");
        for(JsonNode t:tasks.get("items"))
            if(skuCode.equals(t.get("skuCode").asText())) return t.get("id").asLong();
        throw new AssertionError("task not found "+skuCode);
    }

    long count(String sql,Object... args){
        Long n=jdbc.queryForObject(sql,Long.class,args); return n==null?0:n;
    }
    static java.sql.Date dt(LocalDate d){ return java.sql.Date.valueOf(d); }
    static java.sql.Timestamp ts(LocalDateTime t){ return java.sql.Timestamp.valueOf(t); }
    String now(){ return LocalDateTime.now().format(DT); }
    String reportBody(long taskId,String price){
        return "{\"taskId\":"+taskId+",\"requestId\":\""+UUID.randomUUID()+"\",\"reportType\":\"NORMAL\",\"price\":"+price
            +",\"collectedAt\":\""+now()+"\",\"attachmentIds\":[],\"correctionReason\":\"测试更正\"}";
    }

    @Test void r1Boundary240NotTrigger241Triggers() throws Exception {
        String store=login("store_south","Demo@123");
        String reg=login("regulator","Demo@123");
        long south=storeIdByName(reg,"临江南向店");
        long task=taskId(store,south,"WATER-550");
        JsonNode r1=postJson(store,"/api/reports",reportBody(task,"2.40"),200);
        assertEquals("NORMAL",r1.get("judgement").asText());
        assertEquals(20.00,r1.get("deviationRate").asDouble(),0.001);
        assertTrue(r1.get("ticketId").isNull());
        JsonNode r2=postJson(store,"/api/reports",reportBody(task,"2.41"),200);
        assertEquals("R1_ALERT",r2.get("judgement").asText());
        assertEquals(20.50,r2.get("deviationRate").asDouble(),0.001);
        assertFalse(r2.get("ticketId").isNull());
    }

    @Test void r2DiffBoundaryAndDirection() throws Exception {
        String insp=login("inspector","Demo@123");
        String reg=login("regulator","Demo@123");
        long north=storeIdByName(reg,"临江北向店");
        JsonNode a=postJson(insp,"/api/inspections",
            "{\"requestId\":\""+UUID.randomUUID()+"\",\"storeId\":"+north+",\"skuId\":"+skuId(insp,"COLA-330")
            +",\"checkedAt\":\""+now()+"\",\"shelfPrice\":3.00,\"conditionType\":\"NORMAL\",\"receiptPrice\":3.01,\"receiptQty\":1,\"attachmentIds\":[]}",200);
        assertEquals("R2_ALERT",a.get("judgement").asText());
        assertEquals(0.01,a.get("diffAmount").asDouble(),0.001);
        assertEquals("HIGH",a.get("direction").asText());
        JsonNode b=postJson(insp,"/api/inspections",
            "{\"requestId\":\""+UUID.randomUUID()+"\",\"storeId\":"+north+",\"skuId\":"+skuId(insp,"TEA-500")
            +",\"checkedAt\":\""+now()+"\",\"shelfPrice\":3.00,\"conditionType\":\"NORMAL\",\"receiptPrice\":3.00,\"receiptQty\":1,\"attachmentIds\":[]}",200);
        assertEquals("NORMAL",b.get("judgement").asText());
        assertTrue(b.get("direction").isNull());
        JsonNode c=postJson(insp,"/api/inspections",
            "{\"requestId\":\""+UUID.randomUUID()+"\",\"storeId\":"+north+",\"skuId\":"+skuId(insp,"NOODLE-100")
            +",\"checkedAt\":\""+now()+"\",\"shelfPrice\":4.50,\"conditionType\":\"NORMAL\",\"receiptPrice\":4.49,\"receiptQty\":1,\"attachmentIds\":[]}",200);
        assertEquals("R2_ALERT",c.get("judgement").asText());
        assertEquals(-0.01,c.get("diffAmount").asDouble(),0.001);
        assertEquals("LOW",c.get("direction").asText());
    }

    @Test void idempotentRetryNoDuplicateTicket() throws Exception {
        String store=login("store_north","Demo@123");
        String reg=login("regulator","Demo@123");
        long north=storeIdByName(reg,"临江北向店");
        long task=taskId(store,north,"COLA-330");
        String req=UUID.randomUUID().toString();
        String body="{\"taskId\":"+task+",\"requestId\":\""+req+"\",\"reportType\":\"NORMAL\",\"price\":9.99,\"collectedAt\":\""+now()+"\",\"attachmentIds\":[]}";
        JsonNode first=postJson(store,"/api/reports",body,200);
        JsonNode second=postJson(store,"/api/reports",body,200);
        assertEquals(first.get("reportId").asLong(),second.get("reportId").asLong());
        assertEquals(first.get("ticketId").asLong(),second.get("ticketId").asLong());
        assertEquals(1,count("SELECT COUNT(*) FROM tickets WHERE rule_type='R1' AND task_id=?",task));
        assertEquals(1,count("SELECT COUNT(*) FROM reports WHERE request_id=?",req));
    }

    @Test void crossStoreForbiddenAndAttachmentScope() throws Exception {
        String south=login("store_south","Demo@123");
        String northUser=login("store_north","Demo@123");
        String reg=login("regulator","Demo@123");
        long north=storeIdByName(reg,"临江北向店");
        mvc.perform(get("/api/tasks?storeId="+north).header("Authorization","Bearer "+south))
            .andExpect(status().isForbidden());
        MockMultipartFile png=new MockMultipartFile("file","shelf.png","image/png",new byte[]{(byte)0x89,0x50,0x4E,0x47});
        MvcResult up=mvc.perform(multipart("/api/attachments").file(png)
            .header("Authorization","Bearer "+northUser)).andExpect(status().isOk()).andReturn();
        long attId=json.readTree(up.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(get("/api/attachments/"+attId).header("Authorization","Bearer "+south))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/attachments/"+attId).header("Authorization","Bearer "+northUser))
            .andExpect(status().isOk());
        // 非图片类型 400
        MockMultipartFile txt=new MockMultipartFile("file","a.txt","text/plain","hello".getBytes());
        mvc.perform(multipart("/api/attachments").file(txt)
            .header("Authorization","Bearer "+northUser)).andExpect(status().isBadRequest());
        // 管理员无业务写权限
        String admin=login("admin","Admin@123");
        postJson(admin,"/api/reports","{\"taskId\":1,\"requestId\":\"x\",\"reportType\":\"NORMAL\",\"price\":1.00}",403);
    }

    @Test void ticketStateConflict409AndFlow() throws Exception {
        String store=login("store_north","Demo@123");
        String reg=login("regulator","Demo@123");
        long north=storeIdByName(reg,"临江北向店");
        long task=taskId(store,north,"TEA-500");
        JsonNode r=postJson(store,"/api/reports",reportBody(task,"9.99"),200);
        long ticket=r.get("ticketId").asLong();
        postJson(reg,"/api/tickets/"+ticket+"/actions","{\"action\":\"APPROVE\",\"requestId\":\""+UUID.randomUUID()+"\"}",409);
        String dispatchReq=UUID.randomUUID().toString();
        JsonNode d=postJson(reg,"/api/tickets/"+ticket+"/actions",
            "{\"action\":\"DISPATCH\",\"requestId\":\""+dispatchReq+"\",\"requirement\":\"核实定价\",\"opinion\":\"派发\"}",200);
        assertEquals("PENDING_RECTIFY",d.get("status").asText());
        postJson(reg,"/api/tickets/"+ticket+"/actions","{\"action\":\"DISPATCH\",\"requestId\":\""+UUID.randomUUID()+"\"}",409);
        JsonNode s=postJson(store,"/api/tickets/"+ticket+"/actions",
            "{\"action\":\"SUBMIT_RECTIFY\",\"requestId\":\""+UUID.randomUUID()+"\",\"opinion\":\"已调价\"}",200);
        assertEquals("PENDING_REVIEW",s.get("status").asText());
        JsonNode a=postJson(reg,"/api/tickets/"+ticket+"/actions",
            "{\"action\":\"APPROVE\",\"requestId\":\""+UUID.randomUUID()+"\",\"opinion\":\"通过\"}",200);
        assertEquals("CLOSED",a.get("status").asText());
        // 相同 requestId 重试返回原结果
        JsonNode retry=postJson(reg,"/api/tickets/"+ticket+"/actions",
            "{\"action\":\"DISPATCH\",\"requestId\":\""+dispatchReq+"\"}",200);
        assertEquals("PENDING_RECTIFY",retry.get("status").asText());
    }

    @Test void generateTasksDedup() throws Exception {
        String reg=login("regulator","Demo@123");
        JsonNode again=postJson(reg,"/api/tasks/generate","{\"date\":\""+LocalDate.now()+"\"}",200);
        assertEquals(0,again.get("created").asInt());
        assertTrue(again.get("total").asInt()>0);
        String tomorrow=LocalDate.now().plusDays(1).toString();
        JsonNode first=postJson(reg,"/api/tasks/generate","{\"date\":\""+tomorrow+"\"}",200);
        assertTrue(first.get("created").asInt()>0);
        JsonNode second=postJson(reg,"/api/tasks/generate","{\"date\":\""+tomorrow+"\"}",200);
        assertEquals(0,second.get("created").asInt());
        assertEquals(first.get("total").asInt(),second.get("total").asInt());
    }

    @Test void statisticsTrial80And90() throws Exception {
        String admin=login("admin","Admin@123");
        String suffix=String.valueOf(System.nanoTime()%100000);
        JsonNode region=postJson(admin,"/api/org/regions","{\"name\":\"试算片区"+suffix+"\"}",200);
        long regionId=region.get("id").asLong();
        JsonNode area=postJson(admin,"/api/org/areas","{\"regionId\":"+regionId+",\"name\":\"试算服务区"+suffix+"\"}",200);
        JsonNode store=postJson(admin,"/api/org/stores",
            "{\"areaId\":"+area.get("id").asLong()+",\"code\":\"STAT-"+suffix+"\",\"name\":\"试算店"+suffix+"\",\"direction\":\"NORTH\",\"manager\":\"试\"}",200);
        long storeId=store.get("id").asLong();
        postJson(admin,"/api/users","{\"username\":\"stat_reg_"+suffix+"\",\"displayName\":\"试算监管员\",\"password\":\"Demo@123\",\"role\":\"REGULATOR\",\"regionId\":"+regionId+"}",200);
        String reg=login("stat_reg_"+suffix,"Demo@123");
        // 首次登录须改密
        mvc.perform(get("/api/tasks").header("Authorization","Bearer "+reg)).andExpect(status().isForbidden());
        postJson(reg,"/api/auth/change-password","{\"oldPassword\":\"Demo@123\",\"newPassword\":\"Demo@456\"}",200);
        // 改密递增 token_version，旧 token 失效，须重新登录
        mvc.perform(get("/api/me").header("Authorization","Bearer "+reg)).andExpect(status().isUnauthorized());
        reg=login("stat_reg_"+suffix,"Demo@456");
        JsonNode skus=getJson(reg,"/api/skus");
        for(int i=0;i<10;i++){
            postJson(reg,"/api/supervision-list","{\"storeId\":"+storeId+",\"skuId\":"+skus.get(i).get("id").asLong()
                +",\"validFrom\":\""+LocalDate.now().minusDays(1)+"\"}",200);
        }
        JsonNode gen=postJson(reg,"/api/tasks/generate","{\"date\":\""+LocalDate.now()+"\"}",200);
        assertEquals(10,gen.get("created").asInt());
        List<Long> taskIds=jdbc.queryForList(
            "SELECT id FROM tasks WHERE store_id=? AND biz_date=? ORDER BY id",Long.class,storeId,dt(LocalDate.now()));
        assertEquals(10,taskIds.size());
        for(int i=0;i<9;i++){
            boolean onTime=i<8;
            jdbc.update("UPDATE tasks SET first_submitted_at=?,on_time=? WHERE id=?",
                ts(LocalDate.now().atTime(onTime?9:11,0)),onTime,taskIds.get(i));
            boolean oos=i==0;
            jdbc.update("INSERT INTO reports(task_id,request_id,version,report_type,price,stock_reason,collected_at,submitted_at,judgement) VALUES(?,?,?,?,?,?,?,?,?)",
                taskIds.get(i),"stat-"+suffix+"-"+i,1,oos?"OUT_OF_STOCK":"NORMAL",
                oos?null:new java.math.BigDecimal("2.00"),oos?"断货":null,
                ts(LocalDate.now().atTime(8,50)),ts(LocalDate.now().atTime(onTime?9:11,0)),
                oos?"SKIPPED":"NORMAL");
        }
        JsonNode stats=getJson(reg,"/api/statistics?from="+LocalDate.now()+"&to="+LocalDate.now());
        Map<String,JsonNode> byKey=new HashMap<>();
        for(JsonNode m:stats.get("metrics")) byKey.put(m.get("key").asText(),m);
        assertEquals("80.00%",byKey.get("onTimeRate").get("value").asText());
        assertEquals(8,byKey.get("onTimeRate").get("numerator").asInt());
        assertEquals(10,byKey.get("onTimeRate").get("denominator").asInt());
        assertEquals("90.00%",byKey.get("currentRate").get("value").asText());
    }

    @Test void ruleOverlap409AndPendingBaseRecalc() throws Exception {
        String reg=login("regulator","Demo@123");
        long water=skuId(reg,"WATER-550");
        JsonNode me=getJson(reg,"/api/me");
        long regionId=me.get("regionId").asLong();
        postJson(reg,"/api/rules","{\"regionId\":"+regionId+",\"skuId\":"+water
            +",\"referencePrice\":2.10,\"upliftRatio\":0.20,\"source\":\"采价\",\"validFrom\":\""
            +LocalDate.now().plusDays(1)+"T00:00:00\",\"validTo\":\""+LocalDate.now().plusDays(30)+"T00:00:00\",\"attachmentIds\":[]}",409);
        postJson(reg,"/api/rules","{\"regionId\":"+regionId+",\"skuId\":"+water
            +",\"referencePrice\":-1,\"upliftRatio\":0.20,\"validFrom\":\""+now()+"\"}",422);
        // 待补基准 -> 发布参考价后重算
        String store=login("store_north","Demo@123");
        long north=storeIdByName(reg,"临江北向店");
        long task=taskId(store,north,"CHOC-60");
        JsonNode r=postJson(store,"/api/reports",reportBody(task,"5.00"),200);
        assertEquals("PENDING_BASE",r.get("judgement").asText());
        long choc=skuId(reg,"CHOC-60");
        JsonNode rule=postJson(reg,"/api/rules","{\"regionId\":"+regionId+",\"skuId\":"+choc
            +",\"referencePrice\":3.00,\"upliftRatio\":0.20,\"source\":\"模拟对照超市采价\",\"sampledOn\":\""+LocalDate.now()
            +"\",\"validFrom\":\""+LocalDate.now().minusDays(1)+"T00:00:00\",\"validTo\":\""+LocalDate.now().plusDays(365)+"T00:00:00\",\"attachmentIds\":[]}",200);
        assertTrue(rule.get("recalculated").asInt()>=1);
        JsonNode detail=getJson(reg,"/api/tasks/"+task);
        assertEquals("R1_ALERT",detail.get("judgement").asText());
        assertFalse(detail.get("ticketId").isNull());
    }

    @Test void supplementAndConditionPending() throws Exception {
        String insp=login("inspector","Demo@123");
        String reg=login("regulator","Demo@123");
        long north=storeIdByName(reg,"临江北向店");
        JsonNode a=postJson(insp,"/api/inspections",
            "{\"requestId\":\""+UUID.randomUUID()+"\",\"storeId\":"+north+",\"skuId\":"+skuId(insp,"BISCUIT-200")
            +",\"checkedAt\":\""+now()+"\",\"shelfPrice\":6.00,\"conditionType\":\"NORMAL\",\"attachmentIds\":[]}",200);
        assertEquals("PENDING_EVIDENCE",a.get("judgement").asText());
        JsonNode s=postJson(insp,"/api/inspections/"+a.get("inspectionId").asLong()+"/supplement",
            "{\"receiptPrice\":6.30,\"receiptQty\":1,\"receiptAt\":\""+now()+"\",\"attachmentIds\":[]}",200);
        assertEquals("R2_ALERT",s.get("judgement").asText());
        assertEquals(0.30,s.get("diffAmount").asDouble(),0.001);
        JsonNode c=postJson(insp,"/api/inspections",
            "{\"requestId\":\""+UUID.randomUUID()+"\",\"storeId\":"+north+",\"skuId\":"+skuId(insp,"MILK-250")
            +",\"checkedAt\":\""+now()+"\",\"shelfPrice\":3.20,\"conditionType\":\"MEMBER\",\"conditionUncertain\":true,\"receiptPrice\":3.50,\"attachmentIds\":[]}",200);
        assertEquals("CONDITION_PENDING",c.get("judgement").asText());
    }

    @Test void authFailuresLogoutAndSeedTickets() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"regulator\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());
        String reg=login("regulator","Demo@123");
        JsonNode tickets=getJson(reg,"/api/tickets?status=PENDING_CHECK&size=100");
        boolean hasR1=false,hasR2=false;
        for(JsonNode t:tickets.get("items")){
            if("R1".equals(t.get("ruleType").asText())) hasR1=true;
            if("R2".equals(t.get("ruleType").asText())) hasR2=true;
        }
        assertTrue(hasR1&&hasR2,"种子应预置 R1/R2 待核查工单");
        String south=login("store_south","Demo@123");
        postJson(south,"/api/auth/logout","{}",200);
        mvc.perform(get("/api/me").header("Authorization","Bearer "+south)).andExpect(status().isUnauthorized());
    }
}
