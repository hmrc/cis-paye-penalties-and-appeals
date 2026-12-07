/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.cispayepenaltiesandappeals.utils

import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import uk.gov.hmrc.cispayepenaltiesandappeals.models.SubmitAppealRequest

import java.time.{Instant, LocalDate}

class ChrisSubmissionHelperSpec extends AnyWordSpec with Matchers {

  private val fixedTimestamp = Instant.parse("2026-12-03T17:08:58Z")
  private val credentialId = "cred-1234567890"
  private val userType = "Other"

  private val fullSubmission = SubmitAppealRequest(
    penaltyId             = 123456789L,
    penaltyType           = "C",
    appellantType         = "Contractor",
    reasonCode            = "18",
    excuseEndDate         = Some(LocalDate.of(2026, 11, 15)),
    additionalInformation = Some("Dog ate homework")
  )

  "ChrisSubmissionHelper.toXml" should {

    "build a valid ChRIS envelope with all optional fields populated" in {
      val xml = ChrisSubmissionHelper.toXml(fullSubmission, userType, credentialId, fixedTimestamp)

      xml.label mustBe "Envelope"
      xml.namespace mustBe "http://www.hmrc.gov.uk/iforms-channel/submission/envelope/request/1"
      (xml \ "Header" \ "Client" \ "Vendor" \ "ID").text mustBe "9998"
      (xml \ "Header" \ "Client" \ "Product" \ "Name").text mustBe "cis-penaltyappeal-i"
      (xml \ "Header" \ "Submitter" \ "CredentialID").text mustBe credentialId
      (xml \ "Header" \ "Language").text mustBe "eng"
      (xml \ "Header" \ "DateCreated").text mustBe "2026-12-03T17:08:58Z"

      val appealRoot = (xml \ "Body" \ "CISPenaltyAppeal").head
      appealRoot.namespace mustBe "http://www.hmrc.gov.uk/iforms-channel/cis-penalty-appeal/1"

      val defaultNode = (appealRoot \ "Default").head
      (defaultNode \ "@UniqueID").text mustBe "123456789"
      (defaultNode \ "@PenaltyType").text mustBe "C"

      val appealNode = (defaultNode \ "Appeal").head
      (appealNode \ "Appellant").text mustBe "Contractor"
      (appealNode \ "AppealReasonCode").text mustBe "18"
      (appealNode \ "ExcuseDate").text mustBe "2026-11-15"
      (appealNode \ "AdditionalInformation").text mustBe "Dog ate homework"
    }

    "omit optional fields when they are None" in {
      val minimalSubmission = fullSubmission.copy(
        excuseEndDate         = None,
        additionalInformation = None
      )

      val xml        = ChrisSubmissionHelper.toXml(minimalSubmission, userType, credentialId, fixedTimestamp)
      val appealNode = xml \ "Body" \ "CISPenaltyAppeal" \ "Default" \ "Appeal"

      (appealNode \ "ExcuseDate") mustBe empty
      (appealNode \ "AdditionalInformation") mustBe empty
    }
  }
}
