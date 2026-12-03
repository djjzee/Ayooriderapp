#!/usr/bin/env python3
"""Apply the PAYMONGO-GATED personal GCash QR changes to checked-out AYOO source.

No GitHub access or Codex required. Never changes live server settings or moves money.
Abort on unexpected source so partial/corrupt edits cannot happen.
"""
import argparse
import shutil
from pathlib import Path

OPS=[]
def edit(repo,path,old,new):
    OPS.append((repo,path,old,new))

def parser_patch():
    edit('web','api/v1/_smart_pabili_qrph.php',
'''function ayooSpV3QrAmountCents(string $amount):int {''',
'''/** QR format detection only. GCash ownership is NOT proved by the QR label. */
function ayooSpV3P2pTemplate(array $accounts):bool {
 foreach($accounts as $template){
  if(!is_array($template))continue;
  if(in_array(strtolower(trim((string)($template['00']??''))),['ph.ppmi.p2p','com.p2pqrpay'],true))return true;
 }
 return false;
}
function ayooSpV3QrAmountCents(string $amount):int {''')
    edit('web','api/v1/_smart_pabili_qrph.php',
''''merchant_p2m_candidate'=>ayooSpV3P2mTemplate($accounts),'provider_identity_verified'=>false];''',
''''merchant_p2m_candidate'=>ayooSpV3P2mTemplate($accounts),'personal_p2p_candidate'=>ayooSpV3P2pTemplate($accounts),'provider_identity_verified'=>false];''')

# Shared bootstrap for API and Admin. New helper is a separate small file.
edit('web','api/v1/_smart_pabili_v3.php',
'''require_once __DIR__.'/_smart_pabili_qrph.php';
require_once __DIR__.'/_smart_pabili_v3_payments.php';''',
'''require_once __DIR__.'/_smart_pabili_qrph.php';
require_once __DIR__.'/_smart_pabili_personal_qr.php';
require_once __DIR__.'/_smart_pabili_v3_payments.php';''')

parser_patch()

# A two-person approved settings change can allow the existing personal risk gate;
# it cannot by itself bypass Wallet entitlement, merchant pilot or QR binding.
edit('web','api/v1/_smart_pabili_v3.php',
"$allowed=['model2_enabled','cod_enabled','merchant_cap','rider_day_cap'",
"$allowed=['model2_enabled','cod_enabled','personal_enabled','merchant_cap','rider_day_cap'")

# The existing Rider preview was intentionally read-only. Improve diagnosis;
# separate QR approval from real money so the screenshot no longer confuses the two.
edit('web','api/v1/orders/purchase.php',
'''  $q=$pdo->prepare("SELECT kind,label,status FROM ayoo_sp_v3_recipients WHERE vendor_id=? AND fingerprint=? LIMIT 1");$q->execute([(int)$order['vendor_id'],$decoded['fingerprint']]);$recipient=$q->fetch(PDO::FETCH_ASSOC)?:null;
  $preview=['funding_source'=>$source,'scan_only'=>true,'payment_sent'=>false,'payment_allowed'=>false,'qr_mode'=>$decoded['dynamic']?'dynamic':'static','qr_amount_cents'=>$decoded['amount_cents'],'entered_amount_cents'=>$amount,'amount_matches'=>$decoded['amount_cents']===null||$decoded['amount_cents']===$amount,'merchant_qr_detected'=>(bool)$decoded['merchant_p2m_candidate'],'recipient_label'=>(string)($recipient['label']??$decoded['untrusted_display_name']),'recipient_approved'=>($recipient['status']??'')==='approved','provider_identity_verified'=>false,'provider_decode'=>'not_checked'];''',
'''  $q=$pdo->prepare("SELECT kind,label,status,approved_by FROM ayoo_sp_v3_recipients WHERE vendor_id=? AND fingerprint=? LIMIT 1");$q->execute([(int)$order['vendor_id'],$decoded['fingerprint']]);$recipient=$q->fetch(PDO::FETCH_ASSOC)?:null;
  $qrKind=$decoded['merchant_p2m_candidate']?'merchant_p2m':(!empty($decoded['personal_p2p_candidate'])?'personal_p2p':'unsupported');
  $personalBound=$qrKind==='personal_p2p' && ($recipient['kind']??'')==='personal_gcash'
      && ($recipient['status']??'')==='approved' && ayooPersonalQrApproved($pdo,(int)$order['vendor_id'],$decoded['fingerprint']);
  $amountMatches=$decoded['amount_cents']===null||$decoded['amount_cents']===$amount;
  $scanReason=match(true){
   !$amountMatches=>'cashier_amount_mismatch',
   $source!=='company_funds'=>'source_is_scan_only',
   $qrKind==='personal_p2p'&&!$personalBound=>'personal_gcash_account_not_bound',
   $qrKind==='personal_p2p'=>'personal_qr_recognized_outgoing_not_authorized',
   ($recipient['status']??'')==='revoked'=>'qr_recipient_revoked',
   $recipient===null=>'qr_recipient_not_linked',
   default=>'company_outgoing_not_authorized_in_preview'
  };
  $preview=['funding_source'=>$source,'scan_only'=>true,'payment_sent'=>false,'payment_allowed'=>false,
    'qr_mode'=>$decoded['dynamic']?'dynamic':'static','qr_kind'=>$qrKind,'scan_reason'=>$scanReason,
    'qr_amount_cents'=>$decoded['amount_cents'],'entered_amount_cents'=>$amount,
    'amount_matches'=>$amountMatches,'merchant_qr_detected'=>(bool)$decoded['merchant_p2m_candidate'],
    'personal_recipient_verified'=>$personalBound,
    'recipient_label'=>(string)($recipient['label']??$decoded['untrusted_display_name']),
    'recipient_approved'=>($recipient['status']??'')==='approved'&&($qrKind!=='personal_p2p'||$personalBound),
    'provider_identity_verified'=>false,'provider_decode'=>'not_checked'];''')

# Allow order-specific PERSONAL QR enhanced review proposals to be created;
# the approval branch already exists and enforces distinct Finance approvers.
edit('web','api/v1/_smart_pabili_v3.php',
'''['settings','store','recipient','fund','device','receiptless','incident']''',
'''['settings','store','recipient','fund','device','receiptless','incident','personal_first_use']''')

edit('web','api/v1/_smart_pabili_v3.php',
'''  if(!$r||$r['status']!=='approved'||(int)$r['approved_by']<1||!ayooSpV3MerchantQrKindAllowed((string)$r['kind']))throw new RuntimeException('An independently approved business QR record is required.');''',
'''  $personalContract=($r['kind']??'')==='personal_gcash';
  $kindEligible=$r && (ayooSpV3MerchantQrKindAllowed((string)($r['kind']??''))
        ||($personalContract&&ayooPersonalQrApproved($pdo,(int)$r['vendor_id'],(string)$r['fingerprint'])));
  if(!$r||$r['status']!=='approved'||(int)$r['approved_by']<1||!$kindEligible)throw new RuntimeException('Independently approved merchant or verified personal QR record required.');
  if($personalContract){
   // Personal P2P is a distinct entitlement and provider response contract.
   // A generic QR/P2M contract must NEVER unlock a new personal recipient.
   foreach(['personal_p2p_entitlement_evidence','personal_p2p_status_contract_evidence','personal_p2p_recipient_binding_evidence'] as $key)
    if(mb_strlen(trim((string)($c[$key]??'')))<20)
     throw new RuntimeException('personal_p2p_provider_contract_not_verified');
  }''')

# Inspect preview: classify personal QR, verify exact Finance/partner fingerprint.
edit('web','api/v1/_smart_pabili_v3_payments.php',
'''  $merchantQr=(bool)$decoded['merchant_p2m_candidate'];''',
'''  $merchantQr=(bool)$decoded['merchant_p2m_candidate'];
  $personalQr=!empty($decoded['personal_p2p_candidate']);''')

edit('web','api/v1/_smart_pabili_v3_payments.php',
'''  $merchantRecipient=$merchantQr&&!$recipientRevoked &&
      ($recipient===null || ayooSpV3MerchantQrKindAllowed((string)$recipient['kind']));
  // Fail closed: PayMongo wallet outgoing QR contract remains independently
  // gated, even when the QR and merchant association have been inspected.
  $providerReady=ayooSpV3CanCheckout($pdo);
  if(ayooFinancialLivemode()===1){
   $providerReady=$providerReady&&ayooSpV3LiveCodPilot($pdo,$o);
   $merchantRecipient=$merchantRecipient&&$recipient!==null&&$providerReady&&ayooSpV3CompanyRecipientMatches($recipient,ayooSpV3CompanyContract($pdo));
  }
  $sandboxTest=ayooSpSandboxOrder($pdo,$id)||ayooSpCatalogTestOrder($pdo,$id);
  $ready=$merchantRecipient&&$storeReady&&$amountMatches&&!$paymentLocked
      &&$providerReady&&!ayooSpV3LiveCashCodOrder($o);
  $reason=match(true){
    $recipientRevoked=>'recipient_revoked',
    !$merchantQr||!$merchantRecipient=>'merchant_qr_required_personal_qr_rejected',
    !$storeReady=>'store_approval_required',
    !$amountMatches=>'cashier_or_dynamic_amount_mismatch',
    $paymentLocked=>'payment_already_attempted_hold',
    ayooSpV3LiveCashCodOrder($o)=>'rider_cash_purchase_required',
    !$providerReady=>'outgoing_provider_not_authorized',
    default=>'merchant_qr_ready_for_rider_confirmation'
  };''',
'''  $merchantRecipient=$merchantQr&&!$recipientRevoked &&
      ($recipient===null || ayooSpV3MerchantQrKindAllowed((string)$recipient['kind']));
  $personalRecipient=$personalQr&&!$recipientRevoked&&$recipient!==null
      &&($recipient['kind']??'')==='personal_gcash'
      &&ayooPersonalQrApproved($pdo,(int)$o['vendor_id'],$decoded['fingerprint']);
  $recognizedRecipient=$merchantRecipient||$personalRecipient;
  // Even an APPROVED personal QR cannot authorize any outgoing money while
  // wallet entitlement, provider status contract or company pilot is off.
  $providerReady=ayooSpV3CanCheckout($pdo);
  if(ayooFinancialLivemode()===1){
   $providerReady=$providerReady&&ayooSpV3LiveCodPilot($pdo,$o);
   $recognizedRecipient=$recognizedRecipient&&$recipient!==null&&$providerReady
       &&ayooSpV3CompanyRecipientMatches($recipient,ayooSpV3CompanyContract($pdo));
  }
  $sandboxTest=ayooSpSandboxOrder($pdo,$id)||ayooSpCatalogTestOrder($pdo,$id);
  $ready=$recognizedRecipient&&$storeReady&&$amountMatches&&!$paymentLocked
      &&$providerReady&&!ayooSpV3LiveCashCodOrder($o);
  $reason=match(true){
    $recipientRevoked=>'recipient_revoked',
    $personalQr&&!$personalRecipient=>'personal_gcash_account_not_bound',
    !$merchantQr&&!$personalQr=>'qrph_merchant_or_verified_personal_required',
    !$recognizedRecipient&&$providerReady=>'verified_recipient_not_eligible_for_pilot',
    !$storeReady=>'store_approval_required',
    !$amountMatches=>'cashier_or_dynamic_amount_mismatch',
    $paymentLocked=>'payment_already_attempted_hold',
    ayooSpV3LiveCashCodOrder($o)=>'rider_cash_purchase_required',
    !$providerReady=>'outgoing_provider_not_authorized',
    default=>$personalQr?'verified_personal_qr_ready_for_rider_confirmation':'merchant_qr_ready_for_rider_confirmation'
  };''')

edit('web','api/v1/_smart_pabili_v3_payments.php',
'''    'merchant_recipient_verified'=>$recipient!==null && $merchantRecipient&&!$recipientRevoked,
    'merchant_qr_detected'=>$merchantQr,
    'merchant_label_unverified'=>$recipient===null,''',
'''    'merchant_recipient_verified'=>$recipient!==null && $merchantRecipient&&!$recipientRevoked,
    'personal_qr_detected'=>$personalQr,
    'personal_recipient_verified'=>$personalRecipient,
    'merchant_qr_detected'=>$merchantQr,
    'merchant_label_unverified'=>$recipient===null,''')

# Authorize: permit ONLY two-person approved, exact fingerprint personal QR.
edit('web','api/v1/_smart_pabili_v3_payments.php',
''' if(!$catalogTest && !ayooSpSandboxOrder($pdo,$id)) {
  if(!$decoded['merchant_p2m_candidate'])throw new RuntimeException('merchant_qr_required: Ask the cashier for their QR Ph Merchant code, not personal GCash or an ordinary QR.');
  if(!$merchantConfirmed)throw new RuntimeException('merchant_confirmation_required: Confirm the merchant name displayed at the store before paying.');
 }''',
''' if(!$catalogTest && !ayooSpSandboxOrder($pdo,$id)) {
  $merchant=(bool)$decoded['merchant_p2m_candidate'];
  $personal=!empty($decoded['personal_p2p_candidate']);
  if(!$merchant&&!$personal)throw new RuntimeException('qr_ph_required: Use verified merchant QR or an independently approved personal GCash QR Ph.');
  if($personal&&!ayooPersonalQrApproved($pdo,(int)$o['vendor_id'],$decoded['fingerprint']))
   throw new RuntimeException('personal_gcash_account_not_bound: Finance must independently verify the seller and exact QR before payment.');
  if(!$merchantConfirmed)throw new RuntimeException('recipient_confirmation_required: Confirm the verified beneficiary and exact store amount before paying.');
 }''')

edit('web','api/v1/_smart_pabili_v3_payments.php',
''' if(!$recipient&&!$catalogTest&&!ayooSpSandboxOrder($pdo,$id)){''',
''' if(!$recipient&&!$catalogTest&&!ayooSpSandboxOrder($pdo,$id)&&!empty($decoded['merchant_p2m_candidate'])){''')

edit('web','api/v1/_smart_pabili_v3_payments.php',
''' if(!$recipient)throw new RuntimeException('merchant_qr_required: Merchant QR could not be safely recognized.');
 if(!$catalogTest&&!ayooSpSandboxOrder($pdo,$id)&&!ayooSpV3MerchantQrKindAllowed((string)$recipient['kind']))
  throw new RuntimeException('merchant_qr_required: Personal GCash or bank transfer QR is not accepted.');''',
''' if(!$recipient)throw new RuntimeException('verified_qr_recipient_required: Exact registered recipient not found.');
 if(!$catalogTest&&!ayooSpSandboxOrder($pdo,$id)){
  $personalOk=!empty($decoded['personal_p2p_candidate'])
      &&($recipient['kind']??'')==='personal_gcash'
      &&ayooPersonalQrApproved($pdo,(int)$o['vendor_id'],$decoded['fingerprint']);
  if(!ayooSpV3MerchantQrKindAllowed((string)$recipient['kind'])&&!$personalOk)
    throw new RuntimeException('verified_qr_recipient_required: Unknown or revoked personal QR cannot be paid.');
 }''')

# Risk check; keep all previous strict first-use approval, caps and velocity rules.
edit('web','api/v1/_smart_pabili_v3_payments.php',
''' if($recipient['kind']==='personal_gcash'){
  if(!$s['personal_enabled']||$store['classification']!=='verified_pabili_partner')''',
''' if($recipient['kind']==='personal_gcash'){
  if(!ayooPersonalQrApproved($pdo,(int)$o['vendor_id'],(string)$recipient['fingerprint']))
   throw new RuntimeException('personal_gcash_qr_binding_revoked_or_unverified');
  if(!ayooSpV3CompanyAmountAllowed($amount,$fee,5000))
   throw new RuntimeException('personal_gcash_pilot_max_50_php_including_fee');
  if(!$s['personal_enabled']||$store['classification']!=='verified_pabili_partner')''')

# Allow personal QR in the company contract ONLY WITH a previously approved binding.
edit('web','api/v1/_smart_pabili_v3_payments.php',
''' return ($r['status']??'')==='approved'&&(int)($r['approved_by']??0)>0
    &&(int)($r['id']??0)===(int)$c['recipient_id']
    &&hash_equals((string)$c['recipient_fingerprint'],(string)($r['fingerprint']??''))
    &&ayooSpV3MerchantQrKindAllowed((string)($r['kind']??''));''',
''' $kind=(string)($r['kind']??'');
 return ($r['status']??'')==='approved'&&(int)($r['approved_by']??0)>0
    &&(int)($r['id']??0)===(int)$c['recipient_id']
    &&hash_equals((string)$c['recipient_fingerprint'],(string)($r['fingerprint']??''))
    &&(ayooSpV3MerchantQrKindAllowed($kind)||$kind==='personal_gcash');''')

edit('web','api/v1/_smart_pabili_v3_payments.php',
''' if(!ayooSpV3CompanyRecipientMatches($recipient,$c)||!$decoded['merchant_p2m_candidate']
    ||!hash_equals($c['recipient_fingerprint'],$decoded['fingerprint'])''',
''' $personalQr=!empty($decoded['personal_p2p_candidate']);
 $accountAllowed=(bool)$decoded['merchant_p2m_candidate']
     ||($personalQr&&($recipient['kind']??'')==='personal_gcash'
         &&ayooPersonalQrApproved($pdo,(int)$recipient['vendor_id'],$decoded['fingerprint'])
         &&ayooSpV3CompanyAmountAllowed($amount,(int)$attempt['fee_cents'],5000));
 if(!ayooSpV3CompanyRecipientMatches($recipient,$c)||!$accountAllowed
    ||!hash_equals($c['recipient_fingerprint'],$decoded['fingerprint'])''')

# UI display: P2P QR only shows Pay button if server says payment_allowed;
# this is NOT a button that can force live mode.
edit('rider','app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt',
'''                    Text(source+" · QR verification only",fontWeight=FontWeight.Bold)
                    Text(if(result.optBoolean("merchant_qr_detected"))"Merchant QR Ph" else "Non-merchant / personal QR candidate")
                    Text("QR label: "+result.optString("recipient_label").ifBlank{"Not provided"})''',
'''                    Text(source+" · QR verification only",fontWeight=FontWeight.Bold)
                    Text(when(result.optString("qr_kind")) {
                        "merchant_p2m" -> "Merchant QR Ph (P2M)"
                        "personal_p2p" -> "Personal GCash QR Ph (P2P)"
                        else -> "Unsupported/non-merchant QR"
                    })
                    Text("QR label (not identity proof): "+result.optString("recipient_label").ifBlank{"Not provided"})''')
edit('rider','app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt',
'''                    Text(if(result.optBoolean("recipient_approved"))"Previously approved recipient record found" else "No approved recipient record matched")
                    Text("PayMongo dry decode: "+result.optString("provider_decode").replace('_',' '))''',
'''                    Text(if(result.optBoolean("recipient_approved"))"Exact recipient previously verified by AYOO" else "Exact QR recipient not yet verified by AYOO")
                    Text(securePersonalQrPreviewMessage(result.optString("scan_reason")),fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("PayMongo QR dry decode: "+result.optString("provider_decode").replace('_',' ')+" (no payment)")''')
edit('rider','app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt',
'''                    Text("Store Merchant QR Ph · no payment sent",fontWeight=FontWeight.Bold)''',
'''                    Text(if(review.optBoolean("personal_qr_detected"))"Verified Personal GCash QR Ph · no payment sent" else "Store Merchant QR Ph · no payment sent",fontWeight=FontWeight.Bold)''')
edit('rider','app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt',
'''                        if(review.optBoolean("merchant_qr_detected")) "QR merchant name: ${review.optString("recipient_label")}"''',
'''                        if(review.optBoolean("merchant_qr_detected")||review.optBoolean("personal_recipient_verified")) "QR recipient: ${review.optString("recipient_label")}"''')
edit('rider','app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt',
'''                        else "Not a supported merchant QR",''',
'''                        else "QR recipient requires separate Finance verification",''')
edit('rider','app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt',
'''                    if(review.optBoolean("merchant_qr_detected"))
                        Text("Confirm this is the cashier's genuine business QR for this store. The name in a QR alone is not verified by AYOO.",fontSize = 14.sp)''',
'''                    if(review.optBoolean("merchant_qr_detected")||review.optBoolean("personal_recipient_verified"))
                        Text("Check the cashier's intended beneficiary and exact amount. QR labels alone are not identity proof; AYOO approval and PayMongo final settlement are still required.",fontSize = 14.sp)''')
edit('rider','app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt',
'''private fun secureQrReviewMessage(reason:String):String = when(reason){''',
'''private fun securePersonalQrPreviewMessage(reason:String):String = when(reason){
    "cashier_amount_mismatch" -> "QR amount differs from the cashier amount. No payment allowed."
    "source_is_scan_only" -> "AYOO Pay / Rider Earnings are scan-only and are NOT company payment funds."
    "personal_gcash_account_not_bound" -> "Personal GCash QR recognized, but the exact QR account is not linked to a Finance-verified seller. No money sent."
    "personal_qr_recognized_outgoing_not_authorized" -> "Registered personal QR recognized. PayMongo outgoing entitlement and this order's live authorization are still required."
    "qr_recipient_revoked" -> "The old recipient was revoked; never send funds to this QR."
    "qr_recipient_not_linked" -> "Exact QR recipient was not found in approved AYOO records."
    "company_outgoing_not_authorized_in_preview" -> "This screen checked the QR only; it cannot send funds without an eligible live order."
    else -> "No payment sent. Ask AYOO Finance to review QR association and PayMongo outgoing capability."
}

private fun secureQrReviewMessage(reason:String):String = when(reason){''')
edit('rider','app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt',
'''    "merchant_qr_ready_for_rider_confirmation" -> "Check the printed merchant name and cashier amount before confirming payment."''',
'''    "merchant_qr_ready_for_rider_confirmation" -> "Check the printed merchant name and cashier amount before confirming payment."
    "verified_personal_qr_ready_for_rider_confirmation" -> "Finance verified this personal GCash account for the store. Check beneficiary and exact amount before you confirm."
    "personal_gcash_account_not_bound" -> "Personal GCash QR is not bound to the verified seller. Finance must review the exact QR first."
    "verified_recipient_not_eligible_for_pilot" -> "This recipient is not included in AYOO's approved, one-store live payment pilot."
    "qrph_merchant_or_verified_personal_required" -> "Scan a QR Ph Merchant or verified Personal GCash QR."''')



# Update old policy assertions: an unverified personal QR is still forbidden,
# but an independently approved exact personal recipient is now eligible only
# under the existing live transfer gate. Tests must check the new distinction.
edit('web','tests/smart_pabili_qrph_inspection_test.php',
"""verifyQr(str_contains($inspect,'merchant_qr_required_personal_qr_rejected'),'Personal or non-merchant QR must be rejected in scan-only response');""",
"""verifyQr(str_contains($inspect,'personal_gcash_account_not_bound')&&str_contains($inspect,'ayooPersonalQrApproved'),
 'Unapproved personal QR remains scan-only and must be independently linked to the seller');""")
edit('web','tests/smart_pabili_qrph_inspection_test.php',
"""verifyQr(str_contains($backend,'merchant_confirmation_required:')&&str_contains($backend,'recipient_revoked:'),""",
"""verifyQr(str_contains($backend,'recipient_confirmation_required:')&&str_contains($backend,'recipient_revoked:'),""")
edit('web','tests/smart_pabili_qrph_inspection_test.php',
"""verifyQr(!str_contains($financeReview,"'device','personal_first_use','receiptless'"),'Personal QR approvals are no longer offered as new payment exceptions');""",
"""verifyQr(str_contains($financeReview,"'personal_first_use'"),'Personal first-use reviews require independent Finance approval');""")
edit('web','tests/smart_pabili_qrph_inspection_test.php',
"""verifyQr(str_contains($backend,'merchant_qr_required:') && str_contains($backend,"'merchant_qr',"),
 'Final authorization rejects non-merchants and creates an order-audited merchant record only after rider confirmation');""",
"""verifyQr(str_contains($backend,'personal_gcash_account_not_bound:') && str_contains($backend,"'merchant_qr',"),
 'Personal QR requires exact Finance binding and P2M merchant enrollment remains separate');""")
edit('web','tests/smart_pabili_qrph_inspection_test.php',
"""verifyQr($personal['merchant_p2m_candidate']===false,'QR Ph P2P is not a merchant QR even with valid CRC');""",
"""verifyQr($personal['merchant_p2m_candidate']===false,'QR Ph P2P is not a merchant QR even with valid CRC');
verifyQr($personal['personal_p2p_candidate']===true&&$merchant['personal_p2p_candidate']===false,
 'Personal P2P scan detected separately and never classified as merchant P2M');""")

edit('web','tests/smart_pabili_cart_merchant_policy_test.php',
"""       str_contains($inspect,'merchant_qr_required_personal_qr_rejected') &&""",
"""       str_contains($inspect,'personal_gcash_account_not_bound') &&
       str_contains($inspect,'ayooPersonalQrApproved') &&""")
edit('web','tests/smart_pabili_cart_merchant_policy_test.php',
"""       'Scan-only personal QR rejected without money movement');""",
"""       'Unverified personal QR is held for binding without money movement');""")
edit('web','tests/smart_pabili_cart_merchant_policy_test.php',
"""policy(str_contains($authorize,'merchant_qr_required:') &&
       str_contains($authorize,'merchant_confirmation_required:') &&""",
"""policy(str_contains($authorize,'personal_gcash_account_not_bound:') &&
       str_contains($authorize,'recipient_confirmation_required:') &&""")
edit('web','tests/smart_pabili_cart_merchant_policy_test.php',
"""       'Authorization confirms a real merchant P2M at checkout and preserves risk/cap checks');""",
"""       'Authorization confirms approved merchant or registered personal P2P and preserves risk/cap checks');""")

edit('web','tests/pabili_partner_phase1_guard_test.php',
"""ppGuard(str_contains($payments,'merchant_qr_required: Ask the cashier'),'Existing personal QR rejection retained');""",
"""ppGuard(str_contains($payments,'personal_gcash_account_not_bound: Finance must independently verify'),
 'Personal QR remains blocked until seller and exact QR are independently verified');""")

# Four new website files are INCLUDED in this one script. No extra folders needed.
# This script never calls PayMongo, changes live wallet switches, or deploys to a website.
from datetime import datetime
import base64
import zlib

_EMBEDDED_FILES = {'api/v1/_smart_pabili_personal_qr.php': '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', 'admin/ayoo_personal_gcash_qr.php': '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', 'database/migrations/20261203_personal_gcash_qr_binding.sql': 'eNqlVNFu2jAUfecr7hupBKiauqra1IcUTBstJDQk1fpkhdgQa8F2bYeOv99NgFI6Rh/2FFs+59zje4/T74M/nSbxkx/24yh8hpVYmtwJJQcwUiCVAy7zecVB1W6uaslAG8XqooGAzjcrLh3YV+GKkttBp9+HtOTwmIB1RsglCAuSr7nBvTKcQckN/wZKVhtwCJw9+P0vX69hgVhuNFIcqEV7hBrTshE0vBBaNHXyokALDhxf6Sp3fAA+WF5V3HQtwpYCi7bm27LoXb1KbmwpdONaLQadYUL8lEDq34UEgjFEcQrkZzBLZ5BvlKJaU40MJfOKvhg6F5KhMwteB0AwuAvugyiFLJoF9xEZtfQoC0PwszSmQYTyE4KAaRJM/OQZfpDnHjJ1bhwaoWcUGtiaS6Y+Re2aQK2qTcGBRNnE676/fLfXzRkTzTKvuhcnyZ/UUEYsRdMDw9eCv34GFwynI9yGlrktYfjgJ9711XFhbOb7GZ/EYEzEQhTtJSiOj8OTn7TIm8vLY6h1uavt7vKat1Nq7q1xzmvOcInO1S9cHXgwImM/C1M4EJrZGKWV5YzON+fbvpM+hdsL77GF4ZhORnNHa1fACCOXBhPiXZ8wM8ySBCNDG8As9SdTRB3VOyHysV6t2X/VgziCbNrQ/mkni4LHjDSBhvqFbt/K/qHscvtivLcE947n3Uo0XMF+fyDv3oZ3eCO944T3Dpk9I7MNqvd3cM9wtiHytp/em/eWMY4TgsNtmO+sXUBCxgQbNCSHH8bOn/XwvHOBmcRwkNtASjW6O7QdYzwj6W3tFjer+RUM4zDEfu/3tJaiUIzTQnzv/AG+dcro', 'tests/ayoo_personal_gcash_approved_qr_test.php': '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'}


def main():
    p = argparse.ArgumentParser(description='AYOO website + Rider source patch (offline; no live money)')
    p.add_argument('--apply', action='store_true', help='Apply patch after checking local source')
    p.add_argument('--dry-run', action='store_true', help='Only check. This is the default')
    p.add_argument('--rider-root', type=Path, help='Optional Rider Android project path. By default, folder containing this script')
    p.add_argument('--web-root', type=Path, help='Optional Website project path. By default, your Windows user folder / ayooph.8remixes.com')
    a = p.parse_args()
    home = Path.home()
    roots = {
        'rider': (a.rider_root or Path(__file__).resolve().parent).resolve(),
        'web': (a.web_root or home / 'ayooph.8remixes.com').resolve(),
    }
    print('\nAYOO Website + Rider Patch (staging code only)')
    print('Website:', roots['web'])
    print('Rider  :', roots['rider'])
    print('Mode   :', 'APPLY' if a.apply else 'CHECK ONLY (no files changed)')
    print()
    if not (roots['rider'] / 'app/src/main/java/com/jcdevstudio/ayooriderapp/ui/SecurePabiliPanel.kt').is_file():
        print('STOP: Rider app project was not found. Copy THIS .py file into the top-level Ayooriderapp folder (same folder as app and gradlew.bat).')
        raise SystemExit(2)
    if not (roots['web'] / 'api/v1/_smart_pabili_v3_payments.php').is_file():
        print('STOP: Website project was not found. Check its local path. No files changed.')
        raise SystemExit(2)

    errors = []
    nextdata = {}
    for repo, path, old, new in OPS:
        full = roots[repo] / path
        if not full.is_file():
            errors.append('Missing '+str(full))
            continue
        current = nextdata.get(full)
        if current is None:
            try:
                current = full.read_text(encoding='utf-8')
            except Exception as ex:
                errors.append('Unable to read '+str(full)+': '+str(ex))
                continue
        n = current.count(old)
        if n != 1:
            errors.append(f'Expected 1 match, found {n}: {full.name} / {old[:65]!r}')
            continue
        nextdata[full] = current.replace(old, new, 1)

    for relative in _EMBEDDED_FILES:
        dest = roots['web'] / relative
        if dest.exists():
            errors.append('New website file already exists, will not overwrite: '+str(dest))
    if errors:
        print('STOP: PRE-FLIGHT FAILED. No files have been modified.')
        for e in errors[:35]:
            print('  -', e)
        if len(errors) > 35:
            print('  ...', len(errors)-35, 'more errors')
        print('Send a screenshot of this output. Do NOT force it.')
        raise SystemExit(2)

    affected_web = sum(full.is_relative_to(roots['web']) for full in nextdata)
    affected_rider = len(nextdata) - affected_web
    print(f'CHECK OK: {affected_web} existing website files, {affected_rider} Rider Kotlin file(s),')
    print(f'          plus {len(_EMBEDDED_FILES)} new website files.')
    if not a.apply:
        print('No files were changed. If everything looks correct, run: py -3 .\\AYOO_APPLY_FIX.py --apply')
        return

    # Backups are OUTSIDE Git repositories; do not upload backups to GitHub.
    stamp = datetime.now().strftime('%Y%m%d_%H%M%S')
    backup = home / ('AYOO_BACKUP_BEFORE_GCASH_PATCH_' + stamp)
    if backup.exists():
        raise RuntimeError('Backup folder already exists; run again later instead of overwriting it.')
    print('Backup:', backup)
    backups = {}
    newcreated = []
    for full in nextdata:
        repo = 'web' if full.is_relative_to(roots['web']) else 'rider'
        rel = full.relative_to(roots[repo])
        saved = backup / repo / rel
        saved.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(full, saved)
        backups[full] = saved

    try:
        for full, content in nextdata.items():
            full.write_text(content, encoding='utf-8')
        for relative, encoded in _EMBEDDED_FILES.items():
            dest = roots['web'] / relative
            dest.parent.mkdir(parents=True, exist_ok=True)
            raw = zlib.decompress(base64.b64decode(encoded))
            with dest.open('xb') as f:
                f.write(raw)
            newcreated.append(dest)
    except Exception:
        print('ERROR during patch. Restoring original files...')
        for dest in newcreated:
            dest.unlink(missing_ok=True)
        for original, saved in backups.items():
            shutil.copy2(saved, original)
        print('Restored originals; inspect the error before retrying.')
        raise

    print('\nPATCH APPLIED to LOCAL projects only.')
    print('Backups are here:', backup)
    print('NEXT: Build/debug in Android Studio. Verify website PHP tests on staging.')
    print('DO NOT deploy to live Namecheap or switch on PayMongo live QR transfers yet.')
    print('DB migration and provider P2P settlement evidence are still required.')
    print('Before committing Rider repo, remove this installer .py from the Rider project folder.')


if __name__ == '__main__':
    main()
