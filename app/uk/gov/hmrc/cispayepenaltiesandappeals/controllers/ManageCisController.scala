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
import play.api.libs.json.{JsError, JsValue, Json}
import play.api.mvc.{Action, ControllerComponents}
import uk.gov.hmrc.play.bootstrap.backend.controller.BackendController
import uk.gov.hmrc.cispayepenaltiesandappeals.controllers.actions.IdentifierAction
import uk.gov.hmrc.cispayepenaltiesandappeals.models.{CreateAppealPayload, GetAppealablePenaltiesRequest, GetAppealablePenaltyRequest, GetTaxpayerRequest, GetPenaltyAllowedRequest}
import uk.gov.hmrc.cispayepenaltiesandappeals.services.{AgentAuthorisationService, CisService}
import uk.gov.hmrc.http.UpstreamErrorResponse

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class ManageCisController @Inject()(
                                     cc: ControllerComponents,
                                     auth: IdentifierAction,
                                     service: CisService,
                                     override protected val agentAuthorisationService: AgentAuthorisationService
                                   )(implicit ec: ExecutionContext) extends BackendController(cc) with AgentClientAccess with Logging {


  def createCisAppeal(): Action[JsValue] = auth.async(parse.json) { implicit request =>
    request.body
      .validate[CreateAppealPayload]
      .fold(
        errs =>
          Future.successful(BadRequest(Json.obj("message" -> "Invalid payload", "errors" -> JsError.toJson(errs)))),
        body =>
          withClientAccess(request, ClientService.Cis, body.hmrcOfficeNumber, body.schemeReferenceNumber) {
            service
              .createCisAppeal(body.toRequest)
              .map { result =>
                Created(Json.toJson(result))
              }
              .recover { case t =>
                logger.error("[ManageCisController][createCisAppeal] failed", t)
                InternalServerError(Json.obj("message" -> "Unexpected error"))
              }
          }
      )
  }

  def getCisAppealablePenalties: Action[JsValue] = auth.async(parse.json) { implicit request =>
    request.body
      .validate[GetAppealablePenaltiesRequest]
      .fold(
        errs =>
          Future.successful(BadRequest(Json.obj("message" -> "Invalid payload", "errors" -> JsError.toJson(errs)))),
        body =>
          withClientAccess(request, ClientService.Cis, Some(body.hmrcOfficeNumber), Some(body.schemeReferenceNumber)) {
            service
              .getCisAppealablePenalties(body)
              .map { result =>
                Ok(Json.toJson(result))
              }
              .recover { case t =>
                logger.error("[ManageCisController][getCisAppealablePenalties] failed", t)
                InternalServerError(Json.obj("message" -> "Unexpected error"))
              }
          }
      )
  }

  def getCisAppealablePenalty: Action[JsValue] = auth.async(parse.json) { implicit request =>
    request.body
      .validate[GetAppealablePenaltyRequest]
      .fold(
        errs =>
          Future.successful(BadRequest(Json.obj("message" -> "Invalid payload", "errors" -> JsError.toJson(errs)))),
        body =>
          withClientAccess(request, ClientService.Cis, Some(body.hmrcOfficeNumber), Some(body.schemeReferenceNumber)) {
            service
              .getCisAppealablePenalty(body)
              .map { result =>
                Ok(Json.toJson(result))
              }
              .recover { case t =>
                logger.error("[ManageCisController][getCisAppealablePenalty] failed", t)
                InternalServerError(Json.obj("message" -> "Unexpected error"))
              }
          }
      )
  }

  def getCisTaxpayer(): Action[JsValue] = auth.async(parse.json) { implicit request =>
    request.body
      .validate[GetTaxpayerRequest]
      .fold(
        errs =>
          Future.successful(BadRequest(Json.obj("message" -> "Invalid payload", "errors" -> JsError.toJson(errs)))),
        body =>
          withClientAccess(request, ClientService.Cis, Some(body.hmrcOfficeNumber), Some(body.schemeReferenceNumber)) {
            service
              .getCisTaxpayer(body)
              .map { result =>
                Ok(Json.toJson(result))
              }
              .recover {
                case e: UpstreamErrorResponse if e.statusCode == NOT_FOUND =>
                  logger.warn(s"[ManageCisController][getCisTaxpayer] CIS taxpayer not found: ${e.getMessage}")
                  NotFound(Json.obj("message" -> "CIS taxpayer not found"))
                case t =>
                  logger.error("[ManageCisController][getCisTaxpayer] failed", t)
                  InternalServerError(Json.obj("message" -> "Unexpected error"))
              }
          }
      )
  }

  def getCisPenaltyAllowed: Action[JsValue] = auth.async(parse.json) { implicit request =>
    request.body
      .validate[GetPenaltyAllowedRequest]
      .fold(
        errs =>
          Future.successful(BadRequest(Json.obj("message" -> "Invalid payload", "errors" -> JsError.toJson(errs)))),
        body =>
          withClientAccess(request, ClientService.Cis, Some(f"${body.hmrcOfficeNumber}%03d"), Some(body.schemeReferenceNumber)) {
            service
              .getCisPenaltyAllowed(body)
              .map { result =>
                Ok(Json.toJson(result))
              }
              .recover { case t =>
                logger.error("[ManageCisController][getCisPenaltyAllowed] failed", t)
                InternalServerError(Json.obj("message" -> "Unexpected error"))
              }
          }
      )
  }
}
