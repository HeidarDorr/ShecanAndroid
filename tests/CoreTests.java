package ir.personal.shecan.core;

import java.util.Random;
import java.util.List;

/** Host tests execute the exact production reducer/parser, not a rewritten simulation. */
public final class CoreTests {
    private static long assertions;
    private static void check(boolean condition,String name) {
        assertions++; if(!condition) throw new AssertionError(name);
    }
    private static void eq(Object a,Object b,String name) { check(java.util.Objects.equals(a,b),name+": "+a+" != "+b); }
    private static void reject(String url) {
        try { Endpoint.normalize(url); throw new AssertionError("Accepted invalid URL"); }
        catch(IllegalArgumentException ex) { check(!ex.getMessage().contains("secret"),"no token in exception"); }
    }
    private static void urls() {
        eq(Endpoint.normalize("http://ddns.shecan.ir/update?password=secret"),"https://ddns.shecan.ir/update?password=secret","HTTPS upgrade");
        eq(Endpoint.normalize(" HTTPS://DDNS.SHECAN.IR:443/update?password=a_B-7.%2B+/=~ "),
            "https://ddns.shecan.ir/update?password=a_B-7.%2B+/=~","normalize preserving opaque token");
        check(Endpoint.normalize("http://ddns.shecan.ir:80/update?password=x").startsWith("https://"),"upgrade port 80");
        for(String bad:new String[]{"", "secret", "ftp://ddns.shecan.ir/update?password=secret",
            "https://evil.example/update?password=secret", "https://ddns.shecan.ir.evil.example/update?password=secret",
            "https://user@ddns.shecan.ir/update?password=secret", "https://ddns.shecan.ir@evil.example/update?password=secret",
            "https://ddns.shecan.ir./update?password=secret", "https://ddns.shecan.ir:80/update?password=secret",
            "https://ddns.shecan.ir:8443/update?password=secret", "https://ddns.shecan.ir/update/?password=secret",
            "https://ddns.shecan.ir/%75pdate?password=secret", "https://ddns.shecan.ir/update?password=secret&ip=1.2.3.4",
            "https://ddns.shecan.ir/update?password=secret&password=other", "https://ddns.shecan.ir/update?password=secret#x",
            "https://ddns.shecan.ir/update?Password=secret", "https://ddns.shecan.ir/update?password=",
            "https://ddns.shecan.ir/update?password=sec ret", "https://ddns.shecan.ir/update?password=secret%0d%0aX:y",
            "https://ddns.shecan.ir/update?password=secret%00", "https://ddns.shecan.ir/update?password=secret%GG",
            "https://ddns.shecan.ir/update?password=secret%", "https://ddns.shecan.ir/update?password=secret\\x",
            "https://ddns.shecan.ir/update?password=secret\nX", "https://ddns.shecan.ir/update?password=رمز"}) reject(bad);
        reject(null); reject("https://ddns.shecan.ir/update?password="+"x".repeat(2050));
        Random r=new Random(71);
        for(int i=0;i<5000;i++) {
            String host="evil"+r.nextInt(1_000_000)+".example";
            reject("https://"+host+"/update?password=secret");
        }
    }
    private static void replies() {
        for(String s:List.of("good","nochg","success","updated","ok"," OK \n","192.0.2.1","203.0.113.8"," GOOD \n","\ufeffsuccess",
            "good 1.2.3.4","nochg 255.255.255.255","good 2001:db8::1","nochg ::ffff:192.0.2.1"))
            eq(Reply.parse(200,s,null,0).kind,Reply.Kind.SUCCESS,"success grammar");
        for(String s:List.of("", "unsuccessful", "not success", "{\"success\":true}","<html>success</html>",
            "good evil.example", "good 1.2.3.4 bad", "good 256.0.0.1", "good 01.2.3.4", "good 1", "good ::g", "good 1:2:3",
            "updated but invalid", "success\nerror", "a".repeat(4097)))
            eq(Reply.parse(200,s,null,0).kind,Reply.Kind.UNKNOWN,"unconfirmed grammar");
        eq(Reply.parse(200,"192.0.2.1",null,0).evidence,Reply.Evidence.IPV4_LITERAL,"bare IPv4 evidence");
        eq(Reply.parse(200,"ok",null,0).evidence,Reply.Evidence.TOKEN_OK,"OK evidence");
        for(String s:List.of("192.0.2.256","192.0.2","192.0.2.1:443","192.0.2.1.example",
                "192.0.2.1 error","http://192.0.2.1","192.0.2.1\ninvalid","01.2.3.4","ok invalid",
                "not ok","{\"ip\":\"192.0.2.1\"}","<html>192.0.2.1</html>","2001:db8::1"))
            eq(Reply.parse(200,s,null,0).kind,Reply.Kind.UNKNOWN,"never accept an IP substring");
        eq(Reply.parse(200,"<html>ok</html>",null,0).evidence,Reply.Evidence.HTML_UNRECOGNIZED,"safe HTML diagnosis");
        eq(Reply.parse(200,"{\"ok\":true}",null,0).evidence,Reply.Evidence.JSON_UNRECOGNIZED,"safe JSON diagnosis");
        eq(Reply.parse(408,"ok",null,0).kind,Reply.Kind.RETRY,"HTTP timeout is retryable");
        eq(Reply.parse(500,"192.0.2.1",null,0).kind,Reply.Kind.RETRY,"server status overrides IP");
        eq(Reply.parse(204,"192.0.2.1",null,0).kind,Reply.Kind.UNKNOWN,"204 cannot confirm IP");
        for(String s:List.of("badauth","forbidden","notfqdn","nohost","invalid","unauthorized","abuse"))
            eq(Reply.parse(200,s,null,0).kind,Reply.Kind.AUTH_ERROR,"auth grammar");
        for(int code:new int[]{301,302,307,308,404,204})
            check(Reply.parse(code,code==204?"":"success",null,0).kind!=Reply.Kind.SUCCESS,"HTTP success not enough");
        eq(Reply.parse(403,"good",null,0).kind,Reply.Kind.AUTH_ERROR,"403 wins");
        eq(Reply.parse(429,"good","120",0).kind,Reply.Kind.RETRY,"429 wins");
        eq(Reply.parseRetryAfter("120",0),120_000L,"seconds");
        eq(Reply.parseRetryAfter("Wed, 21 Oct 2015 07:28:00 GMT",1445412420000L),60_000L,"HTTP date");
        eq(Reply.parseRetryAfter("Wed, 21 Oct 2015 07:28:00 GMT",1445412540000L),0L,"past date");
        eq(Reply.parseRetryAfter("999999999999999999999999999999",0),Long.MAX_VALUE,"huge delay conservative");
        eq(Reply.parseRetryAfter("-5",0),0L,"invalid delay");
        eq(Reply.addSaturated(Long.MAX_VALUE-3,10),Long.MAX_VALUE,"addition overflow");
    }
    private static final class Fake implements UpdateEngine.Port {
        UpdateEngine e;
        long now=1000, deadline, ticket, active, lastFetch=-1, fetches, schedules, publishes;
        UpdateEngine.Snapshot s;
        Fake() { this(0); }
        Fake(long notBefore) { e=new UpdateEngine(this,notBefore); }
        @Override public void publish(UpdateEngine.Snapshot s) { this.s=s; publishes++; }
        @Override public void scheduleAt(long at) { deadline=at; schedules++; check(at>now,"schedule in future"); }
        @Override public void cancelSchedule() { deadline=0; }
        @Override public void fetch(long t,String key) {
            check(active==0,"single flight"); check(!key.isEmpty(),"no request without key");
            check(lastFetch<0 || now-lastFetch>=UpdateEngine.MIN_GAP_MS,"minimum gap");
            active=t; ticket=t; fetches++; lastFetch=now;
        }
        void enableReady(String key) { e.enable(now); e.network(key,UpdateEngine.Gate.READY,now); }
        void due() {
            check(deadline>0,"deadline exists"); now=Math.max(now,deadline); deadline=0; e.tick(now);
        }
        void advance(long ms) { now+=ms; }
        void complete(Reply r) {
            check(active!=0,"request exists"); long t=active; active=0; e.complete(t,r,now);
        }
        void ok() { complete(new Reply(Reply.Kind.SUCCESS,200,0)); }
        void retry() { complete(new Reply(Reply.Kind.RETRY,0,0)); }
    }
    private static void idleAndEvents() {
        Fake f=new Fake(); f.enableReady("wifi-A"); eq(f.fetches,0L,"debounce"); f.due(); f.ok();
        eq(f.e.phase(),UpdateEngine.Phase.CONFIRMED,"confirmed"); eq(f.deadline,0L,"no steady timer");
        long oldSchedules=f.schedules,oldPublishes=f.publishes;
        for(int i=0;i<10_000;i++) { f.advance(1000); f.e.network("wifi-A",UpdateEngine.Gate.READY,f.now); }
        eq(f.fetches,1L,"unchanged network never polls"); eq(f.schedules,oldSchedules,"no scheduled polling");
        eq(f.publishes,oldPublishes,"no repeated state writes");
        f.e.userPresent(f.now); eq(f.fetches,2L,"unlock after stale refresh"); f.ok();
        f.e.userPresent(f.now+1000); eq(f.fetches,2L,"unlock dedupe");
        f.e.disable(f.now); eq(f.deadline,0L,"off cancels deadlines");
        f.e.network("cell",UpdateEngine.Gate.READY,f.now+1000); eq(f.fetches,2L,"off does not fetch");
    }
    private static void transitions() {
        Fake f=new Fake(); f.enableReady("wifi"); f.due(); long old=f.ticket;
        f.advance(500); f.e.network("cell",UpdateEngine.Gate.READY,f.now);
        eq(f.fetches,1L,"no overlapping update"); f.ok();
        check(f.e.phase()!=UpdateEngine.Phase.CONFIRMED,"stale reply not green");
        eq(f.s.discarded,1L,"stale counted"); f.due(); f.ok();
        eq(f.e.phase(),UpdateEngine.Phase.CONFIRMED,"new net succeeds");
        long success=f.s.successes; f.e.complete(old,new Reply(Reply.Kind.SUCCESS,200,0),f.now);
        eq(f.s.successes,success,"duplicate result ignored");
        f.advance(30_000); f.e.manual(f.now); f.e.disable(f.now); f.ok();
        eq(f.e.phase(),UpdateEngine.Phase.DISABLED,"late success after disable ignored"); eq(f.deadline,0L,"late completion no wake");
        f.e.enable(f.now); f.due();
        f.e.disable(f.now); f.e.enable(f.now); f.ok();
        check(f.e.phase()!=UpdateEngine.Phase.CONFIRMED,"old success not accepted after reenable");
    }
    private static void gates() {
        for(UpdateEngine.Gate gate:UpdateEngine.Gate.values()) {
            if(gate==UpdateEngine.Gate.READY)continue;
            Fake f=new Fake(); f.e.enable(f.now); f.e.network("net",gate,f.now);
            f.advance(60_000); f.e.tick(f.now);
            eq(f.fetches,0L,"gate prevents HTTP "+gate); eq(f.deadline,0L,"gate no timer "+gate);
            f.e.network("net",UpdateEngine.Gate.READY,f.now);
            eq(f.fetches,1L,"ready wakes pending work");
            f.e.network("net",gate,f.now); f.ok();
            check(f.e.phase()!=UpdateEngine.Phase.CONFIRMED,"inflight invalidated by gate");
        }
        Fake s=new Fake(); s.enableReady("net"); s.due(); s.ok();
        s.e.network("net",UpdateEngine.Gate.IDLE,s.now);
        s.advance(1000); s.e.network("net",UpdateEngine.Gate.READY,s.now);
        eq(s.fetches,1L,"idle transition alone does not force fresh HTTP");
    }
    private static void retriesAndCooldown() {
        Fake f=new Fake(); f.enableReady("net"); f.due();
        for(int i=0;i<3;i++) { f.retry(); eq(f.e.phase(),UpdateEngine.Phase.RETRY_WAIT,"retry wait"); f.due(); }
        f.retry(); eq(f.e.phase(),UpdateEngine.Phase.RETRY_EXHAUSTED,"bounded retries");
        eq(f.fetches,4L,"one attempt plus three retries"); eq(f.deadline,0L,"no indefinite error timer");
        f.e.network("net",UpdateEngine.Gate.READY,f.now); eq(f.fetches,4L,"identical event not retry-reset");
        f.advance(16*60_000); f.e.userPresent(f.now); eq(f.fetches,5L,"unlock can recover exhausted budget"); f.ok();
        Fake c=new Fake(601000); c.enableReady("net"); eq(c.deadline,601000L,"restored server cooldown");
        c.e.manual(c.now); eq(c.deadline,601000L,"manual respects cooldown");
        c.e.network("other",UpdateEngine.Gate.READY,c.now); eq(c.deadline,601000L,"network respects cooldown");
        c.due(); c.complete(new Reply(Reply.Kind.RETRY,429,3_600_000));
        long due=c.deadline; c.e.disable(c.now); c.e.enable(c.now);
        eq(c.deadline,due,"toggle cannot bypass server limit");
        c.due(); c.complete(new Reply(Reply.Kind.AUTH_ERROR,403,0));
        eq(c.e.phase(),UpdateEngine.Phase.AUTH_ERROR,"auth state"); eq(c.deadline,0L,"no auth retry loop");
        c.advance(500_000); c.e.network("third",UpdateEngine.Gate.READY,c.now);
        eq(c.e.phase(),UpdateEngine.Phase.AUTH_ERROR,"network does not reset rejected credential");
        long n=c.fetches; c.e.userPresent(c.now); eq(c.fetches,n,"unlock does not reset auth");
        c.e.manual(c.now); eq(c.fetches,n+1,"explicit manual retry after cooldown has elapsed");
        Fake stale=new Fake(); stale.enableReady("a"); stale.due(); stale.e.network("b",UpdateEngine.Gate.READY,stale.now);
        stale.complete(new Reply(Reply.Kind.RETRY,429,600_000));
        check(stale.deadline>=stale.now+600_000,"stale response rate limit still honored");
    }
    private static void fuzz() {
        Random r=new Random(20261203);
        Fake f=new Fake(); f.e.enable(f.now);
        for(int i=0;i<50_000;i++) {
            f.advance(r.nextInt(30_000));
            switch(r.nextInt(9)) {
                case 0 -> f.e.network("net-"+r.nextInt(5),UpdateEngine.Gate.values()[r.nextInt(6)],f.now);
                case 1 -> f.e.manual(f.now);
                case 2 -> f.e.userPresent(f.now);
                case 3 -> f.e.disable(f.now);
                case 4 -> f.e.enable(f.now);
                case 5,6 -> {
                    if(f.active!=0) f.complete(new Reply(Reply.Kind.values()[r.nextInt(5)],200,r.nextInt(4)==0?120_000:0));
                }
                case 7 -> { if(f.deadline>0 && f.now>=f.deadline) { f.deadline=0; f.e.tick(f.now); } }
                default -> f.e.complete(Long.MAX_VALUE,new Reply(Reply.Kind.SUCCESS,200,0),f.now);
            }
            check(f.e.busy()==(f.active!=0),"physical/core inflight consistency");
            check(f.s!=null,"observable state");
            if(f.e.phase()==UpdateEngine.Phase.CONFIRMED) {
                check(f.s.enabled,"confirmed requires enabled"); check(f.s.successes>0,"confirmed requires a current-process success");
            }
        }
    }
    public static void main(String[] args) {
        urls(); replies(); idleAndEvents(); transitions(); gates(); retriesAndCooldown(); fuzz();
        System.out.println("PASS: "+assertions+" assertions; 5000 hostile hosts; 10000 duplicate network events; 50000 seeded state-machine events.");
        System.out.println("Scope: production Java core only. Not an Android compilation, device test, HTTP integration test or battery measurement.");
    }
}
