# Dot sourced by Invoke-A0.ps1 only after the tunnel, JVM and databases are verified.
if ($Mode -ne 'Smoke' -or !$backend -or $backend.HasExited){throw 'Use Invoke-A0.ps1 Smoke'}
function Invoke-App($path,$token,$payload,$step){
    $params=@{Uri="$url/app-api/v1/$path";TimeoutSec=15;MaximumRedirection=0;NoProxy=$true;SkipHttpErrorCheck=$true}
    if ($token){$params.Headers=@{Authorization="Bearer $token"}}
    if ($payload){
        $params.Method='POST'
        $params.ContentType='application/json; charset=utf-8'
        $params.Body=($payload | ConvertTo-Json -Compress)
    }
    $response=Invoke-WebRequest @params
    $body=$response.Content | ConvertFrom-Json
    $data=$body.data
    $snapshot=[ordered]@{step=$step;http=[int]$response.StatusCode;code=$body.code;success=$body.success;traceId=$body.traceId;
        userId=$data.userId;orderId=$data.orderId;paymentId=$data.paymentId;orderStatus=$data.orderStatus;payStatus=$data.payStatus;fundStatus=$data.fundStatus}
    $snapshot | ConvertTo-Json -Compress | Add-Content "$run/http.jsonl"
    if ($response.StatusCode -ne 200){throw "$step HTTP $($response.StatusCode)"}
    if ($step -eq 'anonymous'){
        if ($body.code -ne 20001 -or $body.success -ne $false -or $data){throw 'Unauthenticated access was not denied'}
        return
    }
    if ($body.code -ne 200 -or $body.success -ne $true -or !$data){throw "$step failed: business code $($body.code)"}
    return $data
}
function Invoke-SmokePlan($case,$variables){
    $jar=Join-Path $JMeterHome 'bin/ApacheJMeter.jar'
    if (!(Test-Path $jar)){throw 'JMeter jar missing'}
    $params=@('-Xms64m','-Xmx256m','-jar',$jar,'-n','-t',"$root/performance/jmeter/$case-smoke.jmx",
        '-l',"$run/$case.jtl",'-j',"$run/$case.log",'-Jjmeterengine.nongui.port=0',
        '-Jjmeter.save.saveservice.response_data=false','-Jjmeter.save.saveservice.requestHeaders=false',
        '-Jjmeter.save.saveservice.responseHeaders=false','-Jjmeter.save.saveservice.samplerData=false')
    $variables.CAMPUS_PERF_READY='verified'
    $variables.CAMPUS_PERF_ORDER_ID="$order"
    $variables.CAMPUS_PERF_OWNER_ID="$owner"
    $variables.A0_EVIDENCE=$run
    $process=Start-A0Child java.exe $params $variables $case
    if (!$process.WaitForExit(90000)){ $process.Kill();throw "$case timed out" }
    if ($process.ExitCode){throw "$case CLI failed"}
    Import-Csv "$run/$case.jtl" | Select-Object label,responseCode,success,elapsed | Format-Table
}
$users=@(foreach ($role in 'o','a','b'){Invoke-App 'auth/wx-login' $null @{code="$seed$role"} "login-$role"})
if (@($users.userId | Sort-Object -Unique).Count -ne 3 -or @($users.token | Sort-Object -Unique -CaseSensitive).Count -ne 3 -or
    ($users | Where-Object { !$_.token -or [long]$_.userId -le 0 })){throw 'User separation failed'}
$owner,$a,$b=$users.userId | ForEach-Object {[long]$_}
if ((Invoke-A0Sql "SELECT COUNT(DISTINCT openid) FROM sys_user WHERE id IN ($owner,$a,$b) AND openid LIKE 'a0-$seed%';") -ne '3'){throw 'OpenID mismatch'}
"Distinct authenticated IDs $owner $a $b"
$fixture=@"
START TRANSACTION;
UPDATE sys_user SET runner_status=2 WHERE id IN ($a,$b);
INSERT INTO runner_profile(user_id,runner_no,real_name,phone,approved_time,total_orders)
VALUES ($a,UUID(),'A0 A','13800000000',NOW(),0),($b,UUID(),'A0 B','13800000000',NOW(),0);
INSERT INTO category(category_code,category_name) VALUES(UUID(),'A0 delivery');
SET @cat=LAST_INSERT_ID();
INSERT INTO campus_location_dict(location_code,location_name,location_type) VALUES(UUID(),'Pickup A0',1);
SET @pickup=LAST_INSERT_ID();
INSERT INTO campus_location_dict(location_code,location_name,location_type) VALUES(UUID(),'Drop A0',1);
SET @drop=LAST_INSERT_ID();
INSERT INTO price_quote(quote_no,request_id,user_id,category_id,pickup_location_id,delivery_location_id,base_amount,total_amount,rule_version,expires_at)
VALUES(UUID(),UUID(),$owner,@cat,@pickup,@drop,10,10,'a0-v1',NOW()+INTERVAL 1 HOUR);
SELECT @cat,@pickup,@drop,LAST_INSERT_ID();
COMMIT;
"@
$cat,$pick,$drop,$quote=(Invoke-A0Sql $fixture).Split("`t") | ForEach-Object {[long]$_}
$created=Invoke-App 'orders' $users[0].token @{
    requestId=[guid]::NewGuid().ToString();categoryId=$cat;priceQuoteId=$quote;pickupLocationId=$pick;deliveryLocationId=$drop;
    pickupAddressDetail='Pickup building';deliveryAddressDetail='Test building';contactName='Fixture';contactPhone='13800000000';itemDescription='Test parcel'
} 'create'
$order=[long]$created.orderId
if ($order -le 0 -or $created.userId -ne $owner -or $created.orderStatus -ne 0 -or $created.payStatus -ne 0){throw 'Create failed'}
Invoke-App "orders/$order" $null $null 'anonymous'
Invoke-SmokePlan HTTP01 @{CAMPUS_PERF_OWNER_TOKEN=$users[0].token}
$read=@(Import-Csv "$run/HTTP01.jtl")
if ($read.Count -ne 1 -or $read[0].label -ne 'HTTP01' -or $read[0].success -ne 'true' -or $read[0].responseCode -ne '200'){throw 'HTTP01 assertion'}
$payment=Invoke-App "orders/$order/mock-pay" $users[0].token @{requestId=[guid]::NewGuid().ToString()} 'pay'
if ($payment.orderId -ne $order -or $payment.orderStatus -ne 1 -or $payment.payStatus -ne 1 -or $payment.fundStatus -ne 1){throw 'Pay failed'}
$readySql=@"
INSERT INTO runner_order_recommendation(recommendation_no,order_id,order_no,runner_id)
SELECT UUID(),o.id,o.order_no,p.user_id FROM campus_order o CROSS JOIN runner_profile p
WHERE o.id=$order AND o.user_id=$owner AND o.order_status=1 AND o.pay_status=1 AND o.fund_status=1 AND o.runner_id IS NULL
AND p.user_id IN ($a,$b) AND p.total_orders=0;
SELECT ROW_COUNT();
"@
if ((Invoke-A0Sql $readySql) -ne '2'){throw 'Expected two eligible runners'}
foreach($runner in $users[1..2]){
    $hall=Invoke-App 'runner/order-hall?pageNo=1&pageSize=10' $runner.token $null "hall-$($runner.userId)"
    if ($order -notin $hall.records.orderId){throw 'Order not available in runner hall'}
}
$ra=[guid]::NewGuid().ToString()
$rb=[guid]::NewGuid().ToString()
Invoke-SmokePlan HTTP05 @{
    CAMPUS_PERF_RUNNER_A_ID="$a";CAMPUS_PERF_RUNNER_A_TOKEN=$users[1].token;CAMPUS_PERF_RUNNER_A_REQUEST=$ra
    CAMPUS_PERF_RUNNER_B_ID="$b";CAMPUS_PERF_RUNNER_B_TOKEN=$users[2].token;CAMPUS_PERF_RUNNER_B_REQUEST=$rb
}
$result=& "$PSScriptRoot/Test-AcceptSamples.ps1" -Jtl "$run/HTTP05.jtl" -RunnerA $a -RunnerB $b
$win=$result.winner
$lost=$result.rejected
$req=if($win -eq $a){$ra}else{$rb}
$verify="SET @order_id=$order,@owner_id=$owner,@winner_id=$win,@loser_id=$lost,@winner_request='$req',@winner_before=0,@loser_before=0;`n"+(Get-Content -Raw "$PSScriptRoot/Verify-Http05.sql")
$verify | Set-Content "$run/verify.sql"
$row=Invoke-A0Sql $verify
$row | Tee-Object -FilePath "$run/checks.tsv"
if ($row -ne ("$order`t$win"+("`t1"*10))){throw 'Independent SQL assertions failed'}
$details=@"
START TRANSACTION READ ONLY;
SELECT id,user_id,runner_id,order_status,pay_status,fund_status,version FROM campus_order WHERE id=$order;
SELECT order_id,runner_id,frozen_amount,fund_status,version FROM order_fund_record WHERE order_id=$order;
SELECT event_type,operator_id,from_status,to_status FROM order_status_log WHERE order_id=$order ORDER BY id;
SELECT p.user_id,p.total_orders,r.recommend_status FROM runner_profile p JOIN runner_order_recommendation r ON r.runner_id=p.user_id WHERE r.order_id=$order;
SELECT event_type,event_status,event_payload->>'$.triggerType' FROM outbox_event WHERE (event_type='ETA_ORDER_RECALCULATE' AND aggregate_id=$order) OR id IN (SELECT outbox_event_id FROM order_timeout_task WHERE order_id=$order);
SELECT SUBSTRING_INDEX(idempotent_key,':',2),process_status,response_body->>'$.orderId' FROM idempotent_record WHERE response_body->>'$.orderId'='$order';
COMMIT;
"@
$details | Set-Content "$run/details.sql"
Invoke-A0Sql $details | Tee-Object -FilePath "$run/details.tsv"
