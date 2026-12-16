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

package uk.gov.hmrc.cispayepenaltiesandappeals.controllers

import play.api.Logging
import play.api.libs.json.Json
import play.api.mvc.Result
import play.api.mvc.Results.{BadRequest, Forbidden, InternalServerError}
import uk.gov.hmrc.cispayepenaltiesandappeals.models.auth.IdentifierRequest
import uk.gov.hmrc.cispayepenaltiesandappeals.models.{AgentAuthoriseRequest, AgentAuthorisationResult}
import uk.gov.hmrc.cispayepenaltiesandappeals.services.AgentAuthorisationService
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.http.HeaderCarrierConverter

import scala.concurrent.{ExecutionContext, Future}

/** Which client list the agent is checked against. */
enum ClientService {
  case Cis, Paye
}

/** Per call check that an agent acts for the client named in the request.
  *
  * Organisations are not checked and the block just runs. An agent must name the client (office number and reference),
  * and the check uses the agent's `IRAgentReference` and credential id from the auth token, never from the body.
  *
  *  - agent acts for the client: the block runs
  *  - agent does not act for the client, or the client list is not available: 403
  *  - agent did not name the client: 400
  *  - upstream failure while checking: 500, never a pass
  */
trait AgentClientAccess extends Logging {

  protected def agentAuthorisationService: AgentAuthorisationService

  protected def withClientAccess(request: IdentifierRequest[?],
                                 clientService: ClientService,
                                 hmrcOfficeNumber: Option[String],
                                 schemeReferenceNumber: Option[String])
                                (block: => Future[Result])
                                (using ec: ExecutionContext): Future[Result] =
    request.irAgentId match {
      case None            => block
      case Some(irAgentId) =>
        (hmrcOfficeNumber, schemeReferenceNumber) match {
          case (Some(officeNumber), Some(schemeReference)) =>
            given HeaderCarrier = HeaderCarrierConverter.fromRequest(request)
            val clientToCheck = AgentAuthoriseRequest(officeNumber, schemeReference)

            val outcome: Future[AgentAuthorisationResult] = clientService match {
              case ClientService.Cis  => agentAuthorisationService.authoriseCisAgent(irAgentId, request.credentialId, clientToCheck)
              case ClientService.Paye => agentAuthorisationService.authorisePayeAgent(irAgentId, request.credentialId, clientToCheck)
            }

            outcome
              .map[Either[Result, AgentAuthorisationResult]](Right(_))
              .recover { case t =>
                logger.error("[AgentClientAccess][withClientAccess] client check failed", t)
                Left(InternalServerError(Json.obj("message" -> "Unexpected error")))
              }
              .flatMap {
                case Right(AgentAuthorisationResult.Authorised)            => block
                case Right(AgentAuthorisationResult.NotAuthorised(reason)) =>
                  logger.warn(s"[AgentClientAccess][withClientAccess] agent does not act for this client: $reason")
                  Future.successful(Forbidden)
                case Left(result)                                          => Future.successful(result)
              }

          case _ =>
            Future.successful(
              BadRequest(Json.obj("message" -> "hmrcOfficeNumber and schemeReferenceNumber are required for an agent"))
            )
        }
    }
}
