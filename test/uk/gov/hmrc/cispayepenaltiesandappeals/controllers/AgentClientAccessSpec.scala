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

package uk.gov.hmrc.cispayepenaltiesandappeals.controllers

import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{never, verify, verifyNoInteractions, when}
import play.api.http.Status.{BAD_REQUEST, FORBIDDEN, INTERNAL_SERVER_ERROR, OK}
import play.api.mvc.{Result, Results}
import play.api.test.FakeRequest
import play.api.test.Helpers.status
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.cispayepenaltiesandappeals.base.SpecBase
import uk.gov.hmrc.cispayepenaltiesandappeals.models.AgentAuthorisationResult.{Authorised, NotAuthorised, NoClientRelationship}
import uk.gov.hmrc.cispayepenaltiesandappeals.models.AgentAuthoriseRequest
import uk.gov.hmrc.cispayepenaltiesandappeals.models.auth.IdentifierRequest
import uk.gov.hmrc.cispayepenaltiesandappeals.services.AgentAuthorisationService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.Future

class AgentClientAccessSpec extends SpecBase {

  private val irAgentId   = "123456"
  private val credId      = "cred-1"
  private val client      = AgentAuthoriseRequest("123", "AB456")

  private class Harness(val agentAuthorisationService: AgentAuthorisationService) extends AgentClientAccess {
    def run(request: IdentifierRequest[?],
            clientService: ClientService,
            office: Option[String] = Some("123"),
            reference: Option[String] = Some("AB456")): Future[Result] =
      withClientAccess(request, clientService, office, reference)(Future.successful(Results.Ok("block ran")))
  }

  private trait Setup {
    val mockAuthService: AgentAuthorisationService = mock[AgentAuthorisationService]
    val harness = new Harness(mockAuthService)

    val orgRequest   = IdentifierRequest(FakeRequest(), AffinityGroup.Organisation, credId)
    val agentRequest = IdentifierRequest(FakeRequest(), AffinityGroup.Agent, credId, Some(irAgentId))
  }

  "AgentClientAccess.withClientAccess" - {

    "run the block without any check for an organisation" in new Setup {
      status(harness.run(orgRequest, ClientService.Cis)) mustBe OK
      status(harness.run(orgRequest, ClientService.Paye, None, None)) mustBe OK

      verifyNoInteractions(mockAuthService)
    }

    "run the block for a CIS agent who acts for the client, using the ids from the token" in new Setup {
      when(mockAuthService.authoriseCisAgent(eqTo(irAgentId), eqTo(credId), eqTo(client))(any[HeaderCarrier]))
        .thenReturn(Future.successful(Authorised))

      status(harness.run(agentRequest, ClientService.Cis)) mustBe OK

      verify(mockAuthService).authoriseCisAgent(eqTo(irAgentId), eqTo(credId), eqTo(client))(any[HeaderCarrier])
      verify(mockAuthService, never()).authorisePayeAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier])
    }

    "run the block for a PAYE agent who acts for the client, using the PAYE check" in new Setup {
      when(mockAuthService.authorisePayeAgent(eqTo(irAgentId), eqTo(credId), eqTo(client))(any[HeaderCarrier]))
        .thenReturn(Future.successful(Authorised))

      status(harness.run(agentRequest, ClientService.Paye)) mustBe OK

      verify(mockAuthService).authorisePayeAgent(eqTo(irAgentId), eqTo(credId), eqTo(client))(any[HeaderCarrier])
      verify(mockAuthService, never()).authoriseCisAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier])
    }

    "return 403 and not run the block when the agent does not act for the client" in new Setup {
      when(mockAuthService.authoriseCisAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(NotAuthorised(NoClientRelationship)))

      status(harness.run(agentRequest, ClientService.Cis)) mustBe FORBIDDEN
    }

    "return 403 when the client list is not available" in new Setup {
      when(mockAuthService.authorisePayeAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(NotAuthorised("Failed")))

      status(harness.run(agentRequest, ClientService.Paye)) mustBe FORBIDDEN
    }

    "return 500, not a pass, when the check fails upstream" in new Setup {
      when(mockAuthService.authoriseCisAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("rds down")))

      status(harness.run(agentRequest, ClientService.Cis)) mustBe INTERNAL_SERVER_ERROR
    }

    "return 400 and not check anything when an agent does not name the client" in new Setup {
      status(harness.run(agentRequest, ClientService.Cis, None, None)) mustBe BAD_REQUEST
      status(harness.run(agentRequest, ClientService.Paye, Some("123"), None)) mustBe BAD_REQUEST
      status(harness.run(agentRequest, ClientService.Paye, None, Some("AB456"))) mustBe BAD_REQUEST

      verifyNoInteractions(mockAuthService)
    }
  }
}
