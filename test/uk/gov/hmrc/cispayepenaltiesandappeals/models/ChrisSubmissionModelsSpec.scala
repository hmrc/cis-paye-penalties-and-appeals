/*
 * Copyright 2025 HM Revenue & Customs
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

package uk.gov.hmrc.cispayepenaltiesandappeals.models

import org.scalatest.TryValues.*
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsSuccess, Json}

import java.time.LocalDate
import scala.xml.XML

class ChrisSubmissionModelsSpec extends AnyWordSpec with Matchers {

  private def envelope(
                        receivedTimestamp: String = "2026-09-10T10:00:01Z",
                        acknowledgmentReference: String = "ABCDEFGHIJKLMNO"
                      ): String =
    s"""<Envelope xmlns="http://www.hmrc.gov.uk/iforms-channel/submission/envelope/response/1">
       |  <Header>
       |    <ReceivedTimestamp>$receivedTimestamp</ReceivedTimestamp>
       |    <Form>mgd-return-i/1</Form>
       |  </Header>
       |  <Body>
       |    <Success>
       |      <AcknowledgmentReference>$acknowledgmentReference</AcknowledgmentReference>
       |      <Message>Your submission was received successfully</Message>
       |    </Success>
       |  </Body>
       |</Envelope>""".stripMargin

  "SubmitAppealRequest" should {

    "serialize to JSON correctly" in {
      val request = SubmitAppealRequest(
        penaltyType = "CIS3",
        penaltyId = 1,
        additionalInformation = Some("Some details"),
        reasonCode = "20",
        excuseEndDate = Some(LocalDate.of(2023, 1, 1)),
        appellantType = "contractor"
      )

      val json = Json.toJson(request)

      (json \ "penaltyType").as[String] mustBe "CIS3"
      (json \ "penaltyId").as[Long] mustBe 1
      (json \ "additionalInformation").as[String] mustBe "Some details"
      (json \ "reasonCode").as[String] mustBe "20"
      (json \ "excuseEndDate").as[LocalDate] mustBe LocalDate.of(2023, 1, 1)
      (json \ "appellantType").as[String] mustBe "contractor"
    }

    "deserialize from JSON correctly" in {
      val json = Json.obj(
        "penaltyType" -> "CIS3",
        "penaltyId" -> 1,
        "additionalInformation" -> "Some details",
        "reasonCode" -> "20",
        "excuseEndDate" -> "2023-01-01",
        "appellantType" -> "contractor"
      )

      val result = json.validate[SubmitAppealRequest]

      result mustBe a[JsSuccess[_]]
      val request = result.get

      request.penaltyType mustBe "CIS3"
      request.penaltyId mustBe 1
      request.additionalInformation mustBe Some("Some details")
      request.reasonCode mustBe "20"
      request.excuseEndDate mustBe Some(LocalDate.of(2023, 1, 1))
      request.appellantType mustBe "contractor"
    }

    "fail to deserialize when penaltyType is missing" in {
      val json = Json.obj(
        "penaltyId" -> 1,
        "additionalInformation" -> "Some details",
        "reasonCode" -> "20",
        "excuseEndDate" -> "2023-01-01",
        "appellantType" -> "contractor"
      )

      val result = json.validate[SubmitAppealRequest]

      result.isError mustBe true
    }
  }

  "SubmitAppealResponse" should {

    "serialize to JSON correctly" in {
      val receipt = SubmitAppealResponse(
        acknowledgementReference = "58S41GNKDMEQDUZ",
        submissionTimestamp = "2011-05-13T15:53:36.496"
      )

      val json = Json.toJson(receipt)

      (json \ "acknowledgementReference").as[String] mustBe "58S41GNKDMEQDUZ"
      (json \ "submissionTimestamp").as[String] mustBe "2011-05-13T15:53:36.496"
    }

    "deserialize from JSON correctly" in {
      val json = Json.obj(
        "acknowledgementReference" -> "58S41GNKDMEQDUZ",
        "submissionTimestamp" -> "2011-05-13T15:53:36.496"
      )

      val result = json.validate[SubmitAppealResponse]

      result mustBe a[JsSuccess[_]]
      val request = result.get

      request.acknowledgementReference mustBe "58S41GNKDMEQDUZ"
      request.submissionTimestamp mustBe "2011-05-13T15:53:36.496"
    }

    "fail to deserialize when data is missing" in {
      val json = Json.obj(
        "acknowledgementReference" -> "58S41GNKDMEQDUZ"
      )

      val result = json.validate[SubmitAppealResponse]

      result.isError mustBe true
    }
  }

  "ChrisMgdReturnSubmissionResponse.fromXml" should {

    "parses AcknowledgmentReference and ReceivedTimestamp from a successful envelope" in {
      val xml = XML.loadString(envelope())

      ChrisSubmissionResponse.fromXml(xml).success.value mustBe
        ChrisSubmissionResponse("ABCDEFGHIJKLMNO", "2026-09-10T10:00:01Z")
    }

    "trims surrounding whitespace" in {
      val xml = XML.loadString(
        """<Envelope xmlns="http://www.hmrc.gov.uk/iforms-channel/submission/envelope/response/1">
          |  <Header>
          |    <ReceivedTimestamp>
          |      2026-09-10T10:00:01Z
          |    </ReceivedTimestamp>
          |  </Header>
          |  <Body>
          |    <Success>
          |      <AcknowledgmentReference>
          |        ABCDEFGHIJKLMNO
          |      </AcknowledgmentReference>
          |    </Success>
          |  </Body>
          |</Envelope>""".stripMargin
      )

      ChrisSubmissionResponse.fromXml(xml).success.value mustBe
        ChrisSubmissionResponse("ABCDEFGHIJKLMNO", "2026-09-10T10:00:01Z")
    }

    "fails when AcknowledgmentReference is missing" in {
      val xml = XML.loadString(
        """<Envelope xmlns="http://www.hmrc.gov.uk/iforms-channel/submission/envelope/response/1">
          |  <Header>
          |    <ReceivedTimestamp>2026-09-10T10:00:01Z</ReceivedTimestamp>
          |  </Header>
          |  <Body>
          |    <Success/>
          |  </Body>
          |</Envelope>""".stripMargin
      )

      ChrisSubmissionResponse.fromXml(xml).isFailure mustBe true
    }

    "fails when ReceivedTimestamp is missing" in {
      val xml = XML.loadString(
        """<Envelope xmlns="http://www.hmrc.gov.uk/iforms-channel/submission/envelope/response/1">
          |  <Header/>
          |  <Body>
          |    <Success>
          |      <AcknowledgmentReference>ABCDEFGHIJKLMNO</AcknowledgmentReference>
          |    </Success>
          |  </Body>
          |</Envelope>""".stripMargin
      )

      ChrisSubmissionResponse.fromXml(xml).isFailure mustBe true
    }

    "fails when AcknowledgmentReference is blank" in {
      val xml = XML.loadString(envelope(acknowledgmentReference = "   "))

      ChrisSubmissionResponse.fromXml(xml).isFailure mustBe true
    }

    "fails when ReceivedTimestamp is blank" in {
      val xml = XML.loadString(envelope(receivedTimestamp = ""))

      ChrisSubmissionResponse.fromXml(xml).isFailure mustBe true
    }

    "fails when the document has neither element" in {
      val xml = XML.loadString("<unexpected/>")

      ChrisSubmissionResponse.fromXml(xml).isFailure mustBe true
    }
  }
}
