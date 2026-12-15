package es.nuskysoftware.marketsales.ads

import org.junit.Test

class FreeAdPolicyTest {
 @Test fun frequencyAndLimits() {
 val p=FreeAdPolicy()
 check(p.dailyGoal==10 && p.intervalMinutes==10 && p.banners && p.interstitials)
 check(p.canShow(0,0,500))
 check(!p.canShow(0,1,600000))
 check(p.canShow(1,1,600001))
 check(!p.canShow(9,100,10))
 check(p.canShow(10,1,600001))
 check(!p.shouldLoad(10,false))
 check(p.shouldLoad(10,true))
 check(p.shouldLoad(9,false))
 check(!p.copy(stopAtGoal=true).canShow(10,1,9000000))
 check(!p.copy(stopAtGoal=true).shouldLoad(10,true))
 check(p.copy(stopAtGoal=true).canShow(0,1,9000000))
 check(!p.copy(interstitials=false).canShow(1,0,800000))
 check(!p.copy(intervalMinutes=20).canShow(1,1,600001))
 check(runCatching{p.copy(intervalMinutes=9)}.isFailure)
 check(runCatching{p.copy(dailyGoal=0)}.isFailure)
 }
}
