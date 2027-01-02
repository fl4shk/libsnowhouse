package libsnowhouse

import scala.collection.immutable
import scala.collection.mutable._
import spinal.core._
import spinal.core.formal._
import spinal.core.sim._
import spinal.lib._
import spinal.lib.misc.pipeline._

import libcheesevoyage.general._
import libcheesevoyage.math._
import libcheesevoyage.bus.lcvStall._
import libcheesevoyage.bus.lcvBus._

//case class SnowHouseForIpcBranchPredictorPayload(
//  cfg: SnowHouseConfig
//) extends Bundle {
//  //--------
//  require(
//    cfg.optForIpc
//  )
//  //--------
//  //val nextPc
//  //--------
//}

sealed trait MyForIpcPipeStageKind {
  final def flag: Long = {
    1.toLong << index.toLong
  }
  def index: Int
}

object MyForIpcPipeStageKind {
  case object InstrFetch extends MyForIpcPipeStageKind {
    def index: Int = 0
  }
  case object InstrDecode extends MyForIpcPipeStageKind {
    def index: Int = 1
  }
  case object RegRename extends MyForIpcPipeStageKind {
    def index: Int = 2
  }
  case object OooIssue extends MyForIpcPipeStageKind {
    def index: Int = 3
  }
  case object RegRead extends MyForIpcPipeStageKind {
    def index: Int = 4
  }
  case object Execute extends MyForIpcPipeStageKind {
    def index: Int = 5
  }
  case object WriteBack extends MyForIpcPipeStageKind {
    def index: Int = 6
  }
}

case class SnowHouseForIpcInstrFetchPayload(
  cfg: SnowHouseConfig
) extends Bundle {
  val myRegPcVec = (
    Vec.fill(cfg.lowerMyFanoutRegPc)(
      UInt(cfg.mainAddrWidth bits)
    )
  )
  val myIbusSrc = (
    UInt(cfg.subCfg.lcvIbusEtcCfg.loBusCfg.srcWidth bits)
  )
  val regPcSetItCnt = (
    UInt(cfg.myPsIfRegPcSetItCntWidth bits)
  )
}

case class SnowHouseForIpcInstrDecodePayload(
  cfg: SnowHouseConfig
) extends Bundle {
  require(
    cfg.optForIpc
  )
  //--------
  //val regPcSetItCnt = (
  //  Vec.fill(cfg.lowerMyFanoutMain)(
  //    UInt(
  //      //cfg.instrCntWidth bits
  //      //2 bits
  //      cfg.regPcSetItCntWidth bits
  //    )
  //  )
  //)
  //--------
  val decodeExt = (
    Vec.fill(1)(
      SnowHouseDecodeExt(cfg=cfg)
    )
  )
  val splitOp = (
    SnowHouseSplitOp(cfg=cfg)
  )

  //val op = (
  //  // TODO: *maybe* support a new `splitOp` impl?
  //  Flow(UInt(log2Up(cfg.opInfoMap.size) bits))
  //)

  //val opIsNonFwd = Bool()
  //--------
  val imm = (
    Vec.fill(cfg.lowerMyFanoutMain)(
      UInt(cfg.mainWidth bits)
    )
  )
  //--------
  val encInstr = (
    cfg.exposeDbgInfoEtc
  ) generate (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(cfg.instrMainWidth bits)
    )
  )
  //--------
  val rdGprIdxVec = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(log2Up(cfg.numGprs) bits)
    )
  )
  val wrGprIdxVec = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(log2Up(cfg.numGprs) bits)
    )
  )
  //--------
  val rdGprIsZeroVec = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      //UInt(log2Up(cfg.numGprs) bits)
      Bool()
    )
  )
  val wrGprIsZeroVec = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      //UInt(log2Up(cfg.numGprs) bits)
      Bool()
    )
  )

  val rdGprIsNonZeroVec = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      //UInt(log2Up(cfg.numGprs) bits)
      Bool()
    )
  )
  val wrGprIsNonZeroVec = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      //UInt(log2Up(cfg.numGprs) bits)
      Bool()
    )
  )
}

case class SnowHouseForIpcRegRenamePayload(
  cfg: SnowHouseConfig
) extends Bundle {
  //--------
  val rdRenamedGprIdxVec = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(log2Up(cfg.numRenamedGprs) bits)
    )
  )

  val wrRenamedGprIdxVec = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(log2Up(cfg.numRenamedGprs) bits)
    )
  )
  //--------
}

case class SnowHouseForIpcOooIssuePayload(
  cfg: SnowHouseConfig
) extends Bundle {
  //--------
  //--------
}
case class SnowHouseForIpcRegReadPayload(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  val rdGprWord = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(cfg.mainWidth bits)
    )
  )
  //--------
  val regPcPlusInstrSize = (
    UInt(
      //cfg.mainWidth bits
      cfg.mainAddrWidth bits
    )
  )
  val regPcPlusImm = (
    UInt(
      //cfg.mainWidth bits
      cfg.mainAddrWidth bits
    )
  )
  //--------
  val rdGprFwdIdx = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(log2Up(
        cfg.optForFmaxPsExFwdSize //+ 1
      ) bits)
    )
  )
  //--------
}

case class SnowHouseForIpcExecutePayload(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  val rdGprWord = (
    cfg.exposeDbgInfoEtc
  ) generate (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(cfg.mainWidth bits)
    )
  )
  //--------
  val wrGprWord = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      Flow(UInt(cfg.mainWidth bits))
    )
  )
  //--------
  val myDbusSrc = (
    UInt(cfg.subCfg.lcvDbusEtcCfg.loBusCfg.srcWidth bits)
  )
  //--------
}

case class SnowHouseForIpcWriteBackPayload(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  // NOTE: there are *two* "ForIpc" pipeline payloads with `wrGprWord`:
  // * Execute:
  //   for outputs directly from the Execute pipeline stage,
  //   i.e. anything forwardable.
  // * WriteBack:
  //   the final value written into the general-purpose register file,
  //   including when we obtain the value from, for example,
  //   a load instructions or a multi-cycle instruction.

  val wrGprWord = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      Flow(UInt(cfg.mainWidth bits))
    )
  )
  //--------
}

case class SnowHouseForIpcPayload(
  cfg: SnowHouseConfig,
  mask: Long
) extends Bundle {
  private[libsnowhouse] val _haveInstrFetch = (
    (mask & MyForIpcPipeStageKind.InstrFetch.flag) != 0.toLong
  )
  private[libsnowhouse] val _haveInstrDecode = (
    (mask & MyForIpcPipeStageKind.InstrDecode.flag) != 0.toLong
  )
  private[libsnowhouse] val _haveRegRename = (
    (mask & MyForIpcPipeStageKind.RegRename.flag) != 0.toLong
  )
  private[libsnowhouse] val _haveOooIssue = (
    (mask & MyForIpcPipeStageKind.OooIssue.flag) != 0.toLong
  )
  private[libsnowhouse] val _haveRegRead = (
    (mask & MyForIpcPipeStageKind.RegRead.flag) != 0.toLong
  )
  private[libsnowhouse] val _haveExecute = (
    (mask & MyForIpcPipeStageKind.Execute.flag) != 0.toLong
  )
  private[libsnowhouse] val _haveWriteBack = (
    (mask & MyForIpcPipeStageKind.WriteBack.flag) != 0.toLong
  )
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  // InstrFetch
  val myIf = (
    _haveInstrFetch
  ) generate (
    SnowHouseForIpcInstrFetchPayload(cfg=cfg)
  )

  def myRegPcRange = (
    myIf.myRegPcVec.head.high
    downto log2Up(cfg.instrSizeBytes)
  )
  //--------
  // InstrDecode
  val myId = (
    _haveInstrDecode
  ) generate (
    SnowHouseForIpcInstrDecodePayload(cfg=cfg)
  )
  //--------
  // RegRename
  val myRegRename = (
    _haveRegRename
  ) generate (
    SnowHouseForIpcRegRenamePayload(cfg=cfg)
  )
  //--------
  def rdPhysGprIdxVec = (
    if (cfg.optRegRename) (
      myRegRename.rdRenamedGprIdxVec
    ) else (
      myId.rdGprIdxVec
    )
  )
  def wrPhysGprIdxVec = (
    if (cfg.optRegRename) (
      myRegRename.wrRenamedGprIdxVec
    ) else (
      myId.wrGprIdxVec
    )
  )
  //--------
  // OooIssue
  val myOooIssue = (
    _haveOooIssue
  ) generate (
    SnowHouseForIpcOooIssuePayload(cfg=cfg)
  )
  //--------
  // RegRead
  val myRegRead = (
    _haveRegRead
  ) generate (
    SnowHouseForIpcRegReadPayload(cfg=cfg)
  )
  //--------
  // Execute
  val myEx = (
    _haveExecute
  ) generate (
    SnowHouseForIpcExecutePayload(cfg=cfg)
  )
  //--------
  // Write Back
  val myWb = (
    _haveWriteBack
  ) generate (
    SnowHouseForIpcWriteBackPayload(cfg=cfg)
  )
  //--------
  val bubble = (
    Bool()
  )
  //--------
  def assignSharedFields(
    rhs: SnowHouseForIpcPayload
  ): Unit = {
    //--------
    // InstrFetch
    if (this.myIf != null && rhs.myIf != null) {
      this.myIf := rhs.myIf
    }
    //--------
    // InstrDecode
    if (this.myId != null && rhs.myId != null) {
      this.myId := rhs.myId
    }
    //--------
    // RegRename
    if (this.myRegRename != null && rhs.myRegRename != null) {
      this.myRegRename := rhs.myRegRename
    }
    //--------
    // OooIssue
    if (this.myOooIssue != null && rhs.myOooIssue != null) {
      this.myOooIssue := rhs.myOooIssue
    }
    //--------
    // RegRead
    if (this.myRegRead != null && rhs.myRegRead != null) {
      this.myRegRead := rhs.myRegRead
    }
    //--------
    // Execute
    if (this.myEx != null && rhs.myEx != null) {
      this.myEx := rhs.myEx
    }
    //--------
    // Write Back
    if (this.myWb != null && rhs.myWb != null) {
      this.myWb := rhs.myWb
    }
    //--------
    if (this.bubble != null && rhs.bubble != null) {
      this.bubble := rhs.bubble
    }
    //--------
  }
}

case class SnowHouseForIpcSetPcPayload(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  val srcPc = UInt(cfg.mainAddrWidth bits)
  val dstPc = UInt(cfg.mainAddrWidth bits)
  //--------
}

//case class SnowHouseForIpcBranchPredictorIo(
//  cfg: SnowHouseConfig,
//) extends Component {
//}
//
//case class SnowHouseForIpcBranchPredictor(
//  cfg: SnowHouseConfig,
//) extends Component {
//}

case class SnowHouseForIpcPipeStageInstrFetchIo(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  val down = (
    master(Stream(
      SnowHouseForIpcPayload(
        cfg=cfg,
        mask=(
          MyForIpcPipeStageKind.InstrFetch.flag
        )
      )
    ))
  )
  //--------
  //val lcvIbus = (
  //  master(LcvBusIo(
  //    cfg=cfg.subCfg.lcvIbusEtcCfg.loBusCfg,
  //  ))
  //)
  val myIbusH2dPushStm = (
    master(Stream(
      LcvBusH2dPayload(
        cfg=cfg.subCfg.lcvIbusEtcCfg.loBusCfg,
      )
    ))
  )
  //--------
  val setPc = (
    slave(Flow(
      SnowHouseForIpcSetPcPayload(cfg=cfg)
    ))
  )
  //--------
}

case class SnowHouseForIpcPipeStageInstrFetch(
  cfg: SnowHouseConfig,
) extends Component {
  //--------
  require(
    cfg.optForIpc
  )
  require(
    cfg.haveBranchPredictor
  )
  //--------
  val io = SnowHouseForIpcPipeStageInstrFetchIo(cfg=cfg)
  //--------
  val myH2dPushStm = (
    cloneOf(io.myIbusH2dPushStm)
  )
  myH2dPushStm.addr := (
    RegNext(
      myH2dPushStm.addr,
      init=myH2dPushStm.addr.getZero
    )
  )
  myH2dPushStm.byteSize := log2Up(cfg.instrMainWidth / 8)
  myH2dPushStm.isWrite := False
  myH2dPushStm.data := 0x0

  val nextSrc = cloneOf(myH2dPushStm.src)
  val rSrc = (
    RegNext(
      nextSrc.asSInt,
      //init=nextSrc.getZero,
    )
    init(-2)
  )
  val tempSrcRnw = (
    RegNextWhen(
      next=rSrc,
      cond=myH2dPushStm.fire,
    )
    init(-2)
  )
  nextSrc := rSrc.asUInt
  myH2dPushStm.src := rSrc.asUInt
  when (myH2dPushStm.fire) {
    nextSrc := rSrc.asUInt + 1
  } otherwise {
    myH2dPushStm.src := tempSrcRnw.asUInt
  }

  // NOTE:
  // setting `myH2dPushStm.valid` to a constant `True` can cause issues
  // if the `libsnowhouse` implementation of a CPU is hooked up a
  // non-pipelined `LcvBus` instruction source
  // (such as FL4SHK's own `LcvBusMemSlowUnlessBurst` module)
  myH2dPushStm.valid := False
  val rSeenFirstBusH2dFire = Reg(Bool(), init=False)
  when (
    RegNext(
      True,
      init=False
    )
  ) {
    myH2dPushStm.valid := True
  }

  //--------
  val myIbusTempFork = StreamFork(
    input=myH2dPushStm,
    portCount=2,
    synchronous=true,
  )
  //--------
  io.myIbusH2dPushStm << myIbusTempFork.head
  //--------

  //val stickySetPc = {
  //  val temp = (
  //    Flow(SnowHouseForIpcSetPcPayload(cfg=cfg))
  //  )
  //  //temp.foreach(item => {
  //  //  item := RegNext(item, init=item.getZero)
  //  //})
  //  temp := RegNext(temp, init=temp.getZero)
  //  temp.setName(s"psIf_stickySetPc")
  //}

  //when (io.setPc.valid) {
  //  //stickySetPc.foreach(_.valid := True)
  //  //stickySetPc(0).btbElemWithBrKind.allowOverride
  //  //stickySetPc(0).btbElemWithBrKind := io.setPc.btbElemWithBrKind
  //  //stickySetPc(0).nextPc.allowOverride
  //  //stickySetPc(0).nextPc := io.setPc.nextPc

  //  stickySetPc.valid := True
  //  stickySetPc.payload := io.setPc.payload
  //}
  val rSavedSetPc = (
    RegInit(cloneOf(io.setPc).getZero)
  )

  when (io.setPc.fire) {
    rSavedSetPc.valid := True
    rSavedSetPc.payload := io.setPc.payload
  }

  when (rSavedSetPc.fire) {
    myH2dPushStm.addr := rSavedSetPc.dstPc
  }

  when (
    rSavedSetPc.fire
    && myH2dPushStm.fire
  ) {
    rSavedSetPc.valid := False
  }

  val myDownStmVec = (
    Vec.fill(cfg.optForIpcIbusDelayNumStages)(
      cloneOf(io.down)
    )
  )

  for (idx <- 1 until myDownStmVec.size) {
    if (idx + 1 < myDownStmVec.size) {
      myDownStmVec(idx) <-/< myDownStmVec(idx - 1)
    } else {
      io.down <-/< myDownStmVec(idx)
    }
  }

  myIbusTempFork.last.translateInto(
    //io.down
    myDownStmVec.head
  )(
    dataAssignment=(outp, inp) => {
      outp.myIf.myRegPcVec.foreach(item => {
        item := inp.addr.resize(item.getWidth)
      })
      outp.myIf.myIbusSrc := inp.src
      outp.myIf.regPcSetItCnt.lsb := rSavedSetPc.fire
    }
  )
  //--------
}

case class SnowHouseForIpcPipeStageInstrDecodeIo(
  cfg: SnowHouseConfig
) extends Bundle {
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  val up = (
    slave(Stream(
      SnowHouseForIpcPayload(
        cfg=cfg,
        mask=(
          MyForIpcPipeStageKind.InstrFetch.flag
        )
      )
    ))
  )
  val down = (
    master(Stream(
      SnowHouseForIpcPayload(
        cfg=cfg,
        mask=(
          MyForIpcPipeStageKind.InstrFetch.flag
          | MyForIpcPipeStageKind.InstrDecode.flag
        )
      )
    ))
  )
  //--------
  val myIbusD2hPopStm = (
    slave(Stream(
      LcvBusD2hPayload(
        cfg=cfg.subCfg.lcvIbusEtcCfg.loBusCfg,
      )
    ))
  )
  //--------
}

case class SnowHouseForIpcPipeStageInstrDecode(
  cfg: SnowHouseConfig
) extends Component {
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  val io = SnowHouseForIpcPipeStageInstrDecodeIo(cfg=cfg)
  //--------
  val myBubbleCond = Bool()
  myBubbleCond := (
    RegNext(myBubbleCond, init=False)
  )

  val myDownStmVec = Vec.fill(2)(
    cloneOf(io.down)
  )
  //io.down <-/< myDownStmVec.last
  io.down << myDownStmVec.last
  //--------
  val myTempJoin = StreamJoin(
    //myDownStm,
    io.up,
    io.myIbusD2hPopStm
  )

  //val myInstr = UInt(cfg.instrMainWidth bits)
  val outp = cloneOf(io.down.payload)
  outp.myId.allowOverride
  outp.myId := outp.myId.getZero

  // TODO: multiple instructions in one cycle
  //def myInstr = outp.myId.encInstr.head
  val myInstr = (
    if (outp.myId.encInstr != null) (
      outp.myId.encInstr
    ) else ( // if (outp.encInstr == null)
      UInt(cfg.instrMainWidth bits)
    )
  )

  // TODO: *maybe* the `.throwWhen(...)` is unnecessary?
  myTempJoin.throwWhen(
    myTempJoin._1.myIf.myIbusSrc =/= myTempJoin._2.src
  ).translateInto(myDownStmVec.head)(
    dataAssignment=(myDownOutp, myJoinInp) => {
      //outp.myIf := myJoinInp._1.myIf
      outp.assignSharedFields(myJoinInp._1)

      outp.myId.splitOp.opIsNonFwd := (
        if (cfg.havePsWbMultiCycleStall) (
          outp.myId.splitOp.opIsMultiCycle
          || outp.myId.splitOp.opIsMemAccess
        ) else (
          outp.myId.splitOp.opIsMemAccess
        )
      )
      myInstr := myJoinInp._2.data
      myDownOutp := outp
    }
  )
  val myDoInstrDecodeArea = (
    cfg.forIpcDoInstrDecodeFunc(this)
  )
  //--------
  //val myBubbleArbStm = (
  //  StreamArbiterFactory.lowerFirst.noLock.on(
  //    Vec(
  //      myBubbleStm,
  //      myDownStmVec.head,
  //    )
  //  )
  //)
  //--------
  val linkArr = PipeHelper.mkLinkArr()
  val pInp = Payload(cloneOf(io.down.payload))
  val pOutp = Payload(cloneOf(io.down.payload))
  val cLink = CtrlLink()
  val sLink = StageLink(
    up=cLink.down,
    down={
      val temp = Node()
      temp.setName("sLink_down")
      temp
    }
  )
  val s2mLink = S2MLink(
    up=sLink.down,
    down={
      val temp = Node()
      temp.setName("s2mLink_down")
      temp
    }
  )
  linkArr += cLink
  linkArr += sLink
  linkArr += s2mLink
  //--------
  def up = cLink.up
  def down = cLink.down
  //--------
  //val upPayload = up(pInp)
  val upPayload = Vec.fill(2)(
    cloneOf(io.down.payload)
  )
  upPayload(0) := up(pInp)
  upPayload(1) := RegNext(upPayload(1), init=upPayload(1).getZero)
  when (up.isValid) {
    upPayload(1) := upPayload(0)
  }
  cLink.duplicateWhen(myBubbleCond)

  down(pOutp) := upPayload(1)
  down(pOutp).bubble.allowOverride
  down(pOutp).bubble := myBubbleCond

  case class MyTempOpIsNonFwd(
  ) extends Bundle {
    //--------
    val opIsNonFwd = Bool()
    //--------
    // TODO: support multiple instructions completing per cycle
    // TODO: support register renaming
    val wrGprIdxVec = (
      Vec.fill(cfg.optMaxNumWrGprs)(
        UInt(log2Up(cfg.numGprs) bits)
      )
    )
    //--------
  }

  val myHistTempOpIsNonFwd = {
    val temp = MyTempOpIsNonFwd()
    temp.opIsNonFwd := (
      upPayload(1).myId.splitOp.opIsNonFwd
      && !myBubbleCond
    )
    temp.wrGprIdxVec := upPayload(1).myId.wrGprIdxVec

    History(
      that=temp,
      length=cfg.optForFmaxPsExFwdSize,
      when=(
        down.isFiring // allow bubbles to clear it!
        //up.isFiring
      ),
      init=temp.getZero,
    )
  }

  val myFindFirstMap = (
    upPayload(1).myId.rdGprIdxVec.zipWithIndex.map{
      case (myRdGprIdx, idx) => {
        myHistTempOpIsNonFwd.sFindFirst(item => (
          myRdGprIdx === item.wrGprIdxVec.head
        ))
      }
    }
  )

  val myFindFirst1Vec = Vec(myFindFirstMap.map(_._1))
  val myFindFirst2Vec = Vec(myFindFirstMap.map(_._2))
  //when (LcvOrR(myFindFirst1Vec)) {
  //}

  val rBubbleCnt = (
    RegInit(
      Flow(UInt(log2Up(myHistTempOpIsNonFwd.length) bits)).getZero
    )
  )

  //switch (
  //  rBubbleCnt.fire
  //  ## myFindFirst1Vec.asBits
  //) {
  //  for (idx <- 0 until myFindFirst1Vec.size) {
  //    is (
  //      //(1 << myFindFirst1Vec.asBits.getWidth)
  //      //| 
  //      idx
  //    ) {
  //      myBubbleCond := True

  //      // TODO: more optimized number of stall cycles!
  //      //rBubbleCnt.payload := 
  //    }
  //  }
  //  //default {
  //  //  when (
  //  //    LcvOrR(rBubbleCnt.payload)
  //  //  ) {
  //  //  }
  //  //  rBubbleCnt.payload := rBubbleCnt.payload - 1
  //  //}
  //}

  when (
    up.isValid
    && !rBubbleCnt.fire
    && LcvOrR(myFindFirst1Vec.asBits)
  ) {
    myBubbleCond := True
    // TODO (maybe!):
    // more optimized number of stall cycles when there are more
    // pipeline stages between EX and WB!
    rBubbleCnt.payload := (
      myHistTempOpIsNonFwd.length - 1
    )
  }

  when (
    RegNext(
      (
        down.isFiring
        && rBubbleCnt.fire
        && !LcvOrR(rBubbleCnt.payload)
      ),
      init=False
    )
  ) {
    myBubbleCond := False
  }

  switch (
    down.isFiring
    ## rBubbleCnt.fire
    ## LcvOrR(rBubbleCnt.payload)
  ) {
    is (M"110") {
      rBubbleCnt.valid := False
    }
    is (M"111") {
      rBubbleCnt.payload := rBubbleCnt.payload - 1
    }
    default {
    }
  }
  //--------
  cLink.up.driveFrom(myDownStmVec.head)(
    con=(node, myUpInp) => {
      node(pInp) := myUpInp
    }
  )

  s2mLink.down.driveTo(myDownStmVec.last)(
    con=(myDownOutp, node) => {
      myDownOutp := node(pOutp)
    }
  )

  Builder(linkArr)
  //--------
}

case class SnowHouseForIpcRegReadIo(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  val up = (
    slave(Stream(
      SnowHouseForIpcPayload(
        cfg=cfg,
        mask=(
          MyForIpcPipeStageKind.InstrFetch.flag
          | MyForIpcPipeStageKind.InstrDecode.flag
        )
      )
    ))
  )
  val down = (
    master(Stream(
      SnowHouseForIpcPayload(
        cfg=cfg,
        mask=(
          MyForIpcPipeStageKind.InstrFetch.flag
          | MyForIpcPipeStageKind.InstrDecode.flag
          | MyForIpcPipeStageKind.RegRead.flag
        )
      )
    ))
  )
  //--------
  val setPc = (
    slave(Flow(
      SnowHouseForIpcSetPcPayload(cfg=cfg)
    ))
  )
  //--------
  val myRegFileWrPulse = slave(Flow(
    PipeSimpleDualPortMemDrivePayload(
      dataType=UInt(cfg.mainWidth bits),
      wordCount=cfg.numRenamedGprs,
    )
  ))
  //--------
}

case class SnowHouseForIpcRegRead(
  cfg: SnowHouseConfig,
) extends Component {
  // NOTE: this pipeline stage is heavily based on my other module called
  // `WrPulseRdPipeRamSimpleDualPort`, which is found within
  // `libcheesevoyage`.
  //--------
  val io = SnowHouseForIpcRegReadIo(cfg=cfg)
  val myLinkArr = PipeHelper.mkLinkArr()
  //--------
  val myRamArr = Array.fill(cfg.regFileCfg.modRdPortCnt)(
    RamSimpleDualPort(
      cfg=RamSimpleDualPortConfig(
        wordType=UInt(cfg.mainWidth bits),
        depth=cfg.numRenamedGprs,
        optWrFwd=true,
        init=None,
        initBigInt=Some({
          val myArr = new ArrayBuffer[BigInt]()
          myArr ++= Array.fill(
            //cfg.regFileCfg.wordCountArr(0)
            cfg.numRenamedGprs
          )(BigInt(0))
          myArr
        }),
        arrRamStyleAltera=cfg.regFileMemRamStyleAltera,
        arrRamStyleXilinx=cfg.regFileMemRamStyleXilinx,
        //arrRwAddrCollisionXilinx=cfg.arrRwAddrCollisionXilinx,
        doAsyncRead=(
          //cfg.optRdLatency == 0
          false
        )
      )
    )
  )
  //--------
  myRamArr.foreach(ram => {
    ram.io.ramIo.wrEn := (
      io.myRegFileWrPulse.fire
    )
    ram.io.ramIo.wrAddr := (
      io.myRegFileWrPulse.addr
    )
    ram.io.ramIo.wrData := (
      io.myRegFileWrPulse.data
    )
    //--------
    //ram.io.ramIo.rdEn := False
    //--------
    //ram.io.rdEn := True
    //ram.io.rdAddr := (
    //  RegNext(ram.io.rdAddr, init=ram.io.rdAddr.getZero)
    //)
  })

  case class MainPayload(
  ) extends Bundle {
    val most = cloneOf(io.down.payload)
    val rdMemWord = UInt(cfg.mainWidth bits)
  }

  val mainPayload = Payload(MainPayload())
  val outpPayload = MainPayload()
  outpPayload.allowOverride

  val cFront = CtrlLink()
  val sFront = StageLink(
    up=cFront.down,
    down={
      val temp = Node()
      temp.setName("sFront_down")
      temp
    }
  )
  myLinkArr += cFront
  myLinkArr += sFront

  cFront.up.driveFrom(io.up)(
    con=(node, myInpPayload) => {
      node(mainPayload) := node(mainPayload).getZero
      node(mainPayload).most.allowOverride
      node(mainPayload).most.assignSharedFields(myInpPayload)

      //node(mainPayload).most.myRegRead.regPcPlusImm := (
      //  myInpPayload.myIf.myRegPcVec + 
      //)

      def myRegPcRange = (
        node(mainPayload).most.myIf.myRegPcVec.head.high
        downto log2Up(cfg.instrSizeBytes)
      )

      val tempRegPcPlusInstrSize = (
        //UInt(cfg.mainAddrWidth bits)
        cloneOf(myInpPayload.myIf.myRegPcVec.head)
      )
      tempRegPcPlusInstrSize := (
        myInpPayload.myIf.myRegPcVec.head + cfg.instrSizeBytes
      )
      node(mainPayload).most.myRegRead.regPcPlusInstrSize := (
        myInpPayload.myIf.myRegPcVec.last + cfg.instrSizeBytes
      )

      if (cfg.optShiftRegPcImmAddend) {
        node(mainPayload).most.myRegRead.regPcPlusImm(
          myRegPcRange
        ) := (
          (
            tempRegPcPlusInstrSize(myRegPcRange).asSInt
            + myInpPayload.myId.imm(1).asSInt
          ).asUInt.resize(
            node(mainPayload).most.myRegRead.regPcPlusImm(
              myRegPcRange
            ).getWidth
          )
        )
      } else {
        node(mainPayload).most.myRegRead.regPcPlusImm := (
          (
            myInpPayload.myIf.myRegPcVec(2).asSInt
            + (
              myInpPayload.myId.imm(2).asSInt
            )
          ).asUInt.resize(node(mainPayload).most.myRegRead.regPcPlusImm.getWidth)
        )
      }
    }
  )
  val cFrontArea = new cFront.Area {
    myRamArr.zipWithIndex.foreach{
      case (ram, idx) => {
        ram.io.ramIo.rdEn := True
        ram.io.ramIo.rdAddr := (
          RegNext(
            ram.io.ramIo.rdAddr,
            init=ram.io.ramIo.rdAddr.getZero
          )
        )
        when (down.isReady) {
          ram.io.ramIo.rdAddr := (
            //up(mainPayload).myInpPayload.addr
            up(mainPayload).most.myId.rdGprIdxVec(idx)
          )
        }
      }
    }
  }
  //--------
  val cBack = (
    CtrlLink(
      up=(
        sFront.down
        //sMid.down
      ),
      down={
        val temp = Node()
        temp.setName("cBack_down")
        temp
      }
    )
  )
  myLinkArr += cBack
  val cBackArea = new cBack.Area {

    outpPayload := up(mainPayload)
    outpPayload.most.myRegRead.allowOverride
    outpPayload.most.myRegRead.rdGprWord.zipWithIndex.foreach{
      case (item, idx) => {
        item := myRamArr(idx).io.ramIo.rdData
      }
    }
    //cfg.setWordFunc(
    //  //up(outpPayload).myInpPayload.data, //outp,
    //  outpPayload.myInpPayload.data, //outp,
    //  up(mainPayload).myInpPayload.data, //node(outpPayload).myInpPayload.data,
    //  (
    //    //myFifo.io.pop.payload, //node(outpPayload).rdMemWord,
    //    //Mux(
    //    //  outpPayload.fwdValid,
    //    //  outpPayload.rdMemWord,
    //    //  myRamArr.io.ramIo.rdData,
    //    //)
    //    myRamArr.io.ramIo.rdData
    //  ),
    //  up.isFiring,
    //  io.myExternalInpCond,
    //  Vec(io.wrPulse),
    //)
  }

  val myActualFinalLinkDown: Node = (
    cBack.down
  )

  myActualFinalLinkDown.driveTo(io.down)(
    con=(outp, node) => {
      outp := outpPayload.most
    }
  )
  //--------
  Builder(myLinkArr.toSeq)
  //--------
}


case class SnowHouseForIpcPipeStageExecuteIo(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  val up = (
    slave(Stream(
      SnowHouseForIpcPayload(
        cfg=cfg,
        mask=(
          MyForIpcPipeStageKind.InstrFetch.flag
          | MyForIpcPipeStageKind.InstrDecode.flag
          | MyForIpcPipeStageKind.RegRead.flag
        )
      )
    ))
  )
  val down = (
    master(Stream(
      SnowHouseForIpcPayload(
        cfg=cfg,
        mask=(
          MyForIpcPipeStageKind.InstrFetch.flag
          | MyForIpcPipeStageKind.InstrDecode.flag
          | MyForIpcPipeStageKind.Execute.flag
        )
      )
    ))
  )
  //--------
  val myDbusH2dPushStm = (
    master(Stream(
      LcvBusH2dPayload(
        cfg=cfg.subCfg.lcvDbusEtcCfg.loBusCfg,
      )
    ))
  )
  //--------
  val multiCycleH2dBusVec = (
    cfg.havePsWbMultiCycleStall
  ) generate (
    Vec[Stream[
      MultiCycleHostPayload
    ]]{
      val tempArr = ArrayBuffer[
        Stream[
          MultiCycleHostPayload
        ]
      ]()
      for (
        (group, _) <- cfg.multiCycleOpInfoMap.view
      ) {
        tempArr += Stream(
          MultiCycleHostPayload(
            cfg=cfg,
            group=group,
          )
        )
      }
      tempArr
    }
  )
  if (cfg.havePsWbMultiCycleStall) {
    for (idx <- 0 until multiCycleH2dBusVec.size) {
      master(
        multiCycleH2dBusVec(idx)
      )
    }
  }
  //--------
  val setPc = (
    master(Flow(
      SnowHouseForIpcSetPcPayload(cfg=cfg)
    ))
  )
  //-------- 
}

case class SnowHouseForIpcPipeStageExecute(
  cfg: SnowHouseConfig
) extends Component {
  //--------
  require(
    cfg.optForIpc
  )
  require(
    cfg.havePsWbMultiCycleStall
  )
  //--------
  val io = SnowHouseForIpcPipeStageExecuteIo(cfg=cfg)
  val rTempSetPc = RegInit(cloneOf(io.setPc).getZero)
  rTempSetPc.dstPc.allowOverride
  //rTempSetPc := rTempSetPc.getZero

  // TODO: implement branch prediction
  //io.setPc := rTempSetPc
  io.setPc := io.setPc.getZero
  //--------
  val linkArr = PipeHelper.mkLinkArr()
  val pInp = Payload(cloneOf(io.up.payload))
  val pOutp = Payload(cloneOf(io.down.payload))
  val cLink = CtrlLink()
  val sLink = StageLink(
    up=cLink.down,
    down={
      val temp = Node()
      temp.setName("sLink_down")
      temp
    }
  )
  val s2mLink = S2MLink(
    up=sLink.down,
    down={
      val temp = Node()
      temp.setName("s2mLink_down")
      temp
    }
  )
  linkArr += cLink
  linkArr += sLink
  linkArr += s2mLink
  //--------
  val myBubbleCond = Bool()

  //myBubbleCond := (
  //  //RegNext(myBubbleCond, init=False)
  //  False
  //)
  //--------
  def up = cLink.up
  def down = cLink.down
  //--------
  val inp = cloneOf(io.up.payload)
  val outp = cloneOf(io.down.payload)
  inp := RegNext(inp, init=inp.getZero)

  outp := RegNext(outp, init=outp.getZero)
  //outp.myEx := RegNext(outp.myEx, init=outp.myEx.getZero)
  //outp.myEx := outp.myEx.getZero

  when (
    up.isValid
  ) {
    inp := up(pInp)
    //outp.myIf := inp.myIf
    //outp.myId := inp.myId
    outp.assignSharedFields(inp)
  }

  val myRdGprWord = (
    if (outp.myEx.rdGprWord != null) (
      outp.myEx.rdGprWord
    ) else (
      cloneOf(inp.myRegRead.rdGprWord)
    )
  )
  val myShouldIgnoreInstr = Bool()
  myShouldIgnoreInstr := (
    RegNext(myShouldIgnoreInstr, init=False)
  )
  val myTempDownIsReady = (
    down.isReady
  )

  outp.myEx.wrGprWord(0).valid := (
    //True
    inp.myId.wrGprIsNonZeroVec.head
  )

  val myFullHaveInstrCondPartial = (
    up.isValid
    && !inp.bubble
  )
  val myFullHaveInstrCondUp = (
    myFullHaveInstrCondPartial
    && up.isReady
    && !myShouldIgnoreInstr
  )
  val myFullHaveInstrCondDown = (
    myFullHaveInstrCondPartial
    && myTempDownIsReady
    && !myShouldIgnoreInstr
  )
  //val myFullHaveInstrCond = Vec(
  //  (
  //    myFullHaveInstrCondMost
  //    && up.isReady
  //  ),
  //  (
  //    myFullHaveInstrCondMost
  //    && myTempDownIsReady
  //  )
  //)

  val myDbusHostPayload = BusHostPayload(cfg=cfg, isIbus=false)

  myDbusHostPayload.data := (
    myRdGprWord(1).resize(myDbusHostPayload.data.getWidth)
    //selRdMemWord(0)
  )
  if (cfg.allMainLdstUseGprPlusImm) {
    //println(
    //  "NOTICE: we do have cfg.allMainLdstUseGprPlusImm"
    //)
    myDbusHostPayload.addr(
      myDbusHostPayload.addr.high
      downto cfg.mainAddrWidth
    ) := (
      0x0
    )
    myDbusHostPayload.addr(cfg.mainAddrWidth - 1 downto 0) := (
      myRdGprWord(0)(cfg.mainAddrWidth - 1 downto 0)
      + inp.myId.imm(1)(cfg.mainAddrWidth - 1 downto 0)
    )
  } else {
    myDbusHostPayload.addr := 0x0
  }
  myDbusHostPayload.accKind := (
    inp.myId.decodeExt(0).memAccessKind
  )
  myDbusHostPayload.subKind := (
    inp.myId.decodeExt(0).memAccessSubKind
  )
  myDbusHostPayload.subKindIsLtWordWidth := (
    inp.myId.decodeExt(0).memAccessIsLtWordWidth
  )
  myDbusHostPayload.myLcvDbusByteSize := (
    inp.myId.decodeExt(0).memAccessLcvDbusByteSize
  )
  //io.outpDecodeExt.memAccessKind := (
  //  io.inpDecodeExt(1).memAccessKind
  //)
  //io.outpDecodeExt.memAccessSubKind := (
  //  io.inpDecodeExt(1).memAccessSubKind
  //)
  //io.outpDecodeExt.memAccessIsLtWordWidth := (
  //  io.inpDecodeExt(1).memAccessIsLtWordWidth
  //)
  //io.outpDecodeExt.memAccessLcvDbusByteSize := (
  //  io.inpDecodeExt(1).memAccessLcvDbusByteSize
  //)


  def mySelRdInpWord(
    opInfo: OpInfo,
    idx: Int,
  ): UInt = {
    def innerFunc(
      idx: Int,
    ) = {
      if (idx < 0) {
        require(
          false,
          s"eek! idx:${idx}"
        )
        myRdGprWord(0).getZero
      } else {
        val tempIdx = idx
        opInfo.srcArr(tempIdx) match {
          case SrcKind.Gpr => {
            val zdx = opInfo.myRdMemWordIdxMap.get(tempIdx)
            require(
              zdx != None,
              s"eek! ${opInfo.myRdMemWordIdxMap} ${tempIdx}"
            )

            myRdGprWord(zdx.get)
          }
          case SrcKind.Pc => {
            //regPc
            inp.myIf.myRegPcVec.head
          }
          //case SrcKind.Spr(kind) => {
          //  require(
          //    false,
          //    "Not yet implemented"
          //  )
          //  //kind match {
          //  //  case SprKind.AluFlags => {
          //  //    rAluFlags
          //  //  }
          //  //  case SprKind.Ids => {
          //  //    rIds
          //  //  }
          //  //  case SprKind.Ira => {
          //  //    rIra
          //  //  }
          //  //  case SprKind.Ie => {
          //  //    Cat(rIe).asUInt.resized
          //  //  }
          //  //  case SprKind.Ity => {
          //  //    rIty
          //  //  }
          //  //  case SprKind.Sty => {
          //  //    rSty
          //  //  }
          //  //  case SprKind.Hi => {
          //  //    rHi
          //  //  }
          //  //  case SprKind.Lo => {
          //  //    rLo
          //  //  }
          //  //  case _ => {
          //  //    assert(
          //  //      false,
          //  //      s"not yet implemented"
          //  //      + s"opInfo(${opInfo} ${opInfo.select}) "
          //  //      + s"${opInfo.srcArr(idx)}"
          //  //    )
          //  //    U(s"${cfg.mainWidth}'d0")
          //  //  }
          //  //}
          //}
          //case SrcKind.HiddenReg(kind) => {
          //  require(
          //    false,
          //    "Not yet implemented"
          //  )
          //  //kind match {
          //  //  case HiddenRegKind.IndexReg => {
          //  //    rIndexReg
          //  //  }
          //  //  case HiddenRegKind.MulHiOutp => {
          //  //    rMulHiOutp
          //  //  }
          //  //  case HiddenRegKind.DivHiOutp => {
          //  //    rDivHiOutp
          //  //  }
          //  //  case HiddenRegKind.ModHiOutp => {
          //  //    rModHiOutp
          //  //  }
          //  //}
          //}
          case SrcKind.Imm(/*isSImm*/) => {
            //imm(0)
            inp.myId.imm.head
          }
          case _ => {
            require(
              false,
              s"not yet implemented"
              + s"opInfo(${opInfo} ${opInfo.select}) "
              + s"${opInfo.srcArr(idx)}"
            )
            U(s"${cfg.mainWidth}'d0")
          }
        }
      }
    }
    val ret = innerFunc(idx=idx)
    ret
  }

  def jmpAddrIdx = (
    //1
    0
  )
  def brCondIdx = (
    if (
      !cfg.optInvertTwoRegCmp
    ) (
      Array[Int](0, 1)
    ) else (
      Array[Int](1, 0)
    )
  )

  def setWrOutpWordMain(
    opInfo: OpInfo,
    opInfoIdx: Int,
    //fullOpInfoIdx: Option[Int]=None,
    //isSingleWriteToIds: Boolean=false,
  ): Unit = {
    def selRdInpWord(
      srcArrIdx: Int,
      //gprIdxAddend: Int=0,
    ): UInt = {
      mySelRdInpWord(
        opInfo=opInfo,
        idx=srcArrIdx,
        //gprIdxAddend=gprIdxAddend,
      )
    }
    require(
      //opInfo.dstArr.size == 1 || opInfo.dstArr.size == 2
      opInfo.dstArr.size >= 1 && opInfo.dstArr.size <= 3,
      s"not yet implemented: "
      + s"opInfo(${opInfo}) index:${opInfoIdx}"
    )
    require(
      opInfo.srcArr.size == 1
      || opInfo.srcArr.size == 2
      || opInfo.srcArr.size == 3
      || opInfo.srcArr.size == 4,
      s"not yet implemented: "
      + s"opInfo(${opInfo}) index:${opInfoIdx}"
    )

    opInfo.select match {
      case OpSelect.Cpy => {
        opInfo.cpyOp.get match {
          case CpyOpKind.Cpy => {
            require(
              opInfo.cond == CondKind.Always,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            opInfo.memAccess match {
              case MemAccessKind.NoMemAccess => {
                require(
                  opInfo.dstArr.size == 1,
                  s"invalid opInfo.dstArr.size: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
                require(
                  opInfo.srcArr.size == 1,
                  s"invalid opInfo.srcArr.size: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
                opInfo.dstArr(0) match {
                  case DstKind.Gpr => {
                    outp.myEx.wrGprWord(0).payload := selRdInpWord(0)
                  }
                  case _ => {
                    require(
                      false,
                      s"not yet implemented: "
                      + s"opInfo(${opInfo}) index:${opInfoIdx}"
                    )
                  }
                }
              }
              case mem: MemAccessKind.Mem => {
                val isStore = mem.isStore
                outp.myEx.wrGprWord(0).valid := False
                val tempAddr = (
                  opInfo.addrCalc match {
                    case AddrCalcKind.AtomicLlSc(
                      startSrcIdx
                    ) => {
                      require(
                        false
                      )
                      selRdInpWord(0)
                    }
                    case AddrCalcKind.AddReduce(
                    ) => (
                      selRdInpWord(0)
                    )
                    case kind: AddrCalcKind.LslThenMaybeAdd => (
                      selRdInpWord(0)
                      << kind.options.lslAmount.get
                    )
                  }
                )
                if (!cfg.allMainLdstUseGprPlusImm) {
                  myDbusHostPayload.addr(
                    myDbusHostPayload.addr.high
                    downto cfg.mainAddrWidth
                  ) := 0x0
                  myDbusHostPayload.addr(
                    cfg.mainAddrWidth - 1 downto 0
                  ) := (
                    (
                      opInfo.srcArr.size match {
                        case 1 => (
                          tempAddr
                        )
                        case 2 => (
                          tempAddr + selRdInpWord(1)
                        )
                        case _ => {
                          require(
                            false,
                            s"invalid opInfo.srcArr.size: "
                            + s"opInfo(${opInfo}) "
                            + s"index:${opInfoIdx}"
                          )
                          U(s"${cfg.mainWidth}'d0")
                        }
                      }
                    )(
                      cfg.mainAddrWidth - 1 downto 0
                    )
                  )
                }
              }
            }
          }
          case CpyOpKind.Cpyu => {
            //nextIndexReg := 0x0
            //io.opIsCpyNonJmpAlu := True
            require(
              opInfo.dstArr.size == 1,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            require(
              opInfo.srcArr.size == 1,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            require(
              opInfo.cond == CondKind.Always,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            require(
              opInfo.memAccess == MemAccessKind.NoMemAccess,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            require(
              opInfo.addrCalc match {
                case AddrCalcKind.AddReduce() => {
                  true
                }
                case _ => {
                  false
                }
              },
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            outp.myEx.wrGprWord(0).payload(
              cfg.mainWidth - 1 downto (cfg.mainWidth >> 1)
            ) := (
              selRdInpWord(1)((cfg.mainWidth >> 1) - 1 downto 0)
            )
            
            outp.myEx.wrGprWord(0).payload(
              (cfg.mainWidth >> 1) - 1 downto 0
            ) := (
              selRdInpWord(0)(
                (cfg.mainWidth >> 1) - 1 downto 0
              )
            )
          }
          case CpyOpKind.AtomicLl => {
            require(
              false,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:{opInfoIdx}"
            )
          }
          case CpyOpKind.AtomicSc => {
            require(
              false,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:{opInfoIdx}"
            )
          }
          case CpyOpKind.Jmp => {
            //nextIndexReg := 0x0
            require(
              opInfo.dstArr.size == 1
              || (
                opInfo.dstArr.size == 2
                && (
                  opInfo.srcArr.size == 1
                  || opInfo.srcArr.size == 2
                )
              )
              || opInfo.dstArr.size == 3,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            require(
              opInfo.srcArr.size == 1
              || (
                opInfo.dstArr.size == 2
                && (
                  opInfo.srcArr.size == 1
                  || opInfo.srcArr.size == 2
                )
              ),
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            require(
              opInfo.cond == CondKind.Always,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            require(
              opInfo.memAccess == MemAccessKind.NoMemAccess,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            require(
              opInfo.addrCalc match {
                case AddrCalcKind.AddReduce() => {
                  true
                }
                case _ => {
                  false
                }
              },
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
            if (opInfo.dstArr.size == 1) {
              //io.modMemWordValid.foreach(current => {
              //  current := False
              //})
              outp.myEx.wrGprWord(0).valid := False
            } else if (opInfo.dstArr(1) == DstKind.Spr(SprKind.Ie)) {
              require(
                false,
                s"Not yet implemented"
              )
              ////io.modMemWordValid.foreach(current => {
              ////  current := False
              ////})
              //outp.myEx.wrGprWord(0).valid := False
              //if (opInfo.dstArr.size == 3) {
              //  require(
              //    opInfo.dstArr(2) == DstKind.Spr(SprKind.Ira),
              //    s"not yet implemented: "
              //    + s"opInfo(${opInfo}) index:${opInfoIdx}"
              //  )
              //  require(
              //    opInfo.srcArr(0) == SrcKind.Spr(SprKind.Ids),
              //    s"not yet implemented: "
              //    + s"opInfo(${opInfo}) index:${opInfoIdx}"
              //  )
              //  when (
              //    RegNextWhen(
              //      (
              //        !myShouldIgnoreInstr
              //        //&& io.splitOp.opIsDualWidth
              //      ),
              //      cond=up.isFiring,
              //      init=False
              //    )
              //    && io.splitOp.opIsDualWidth
              //  ) {
              //    nextIra := (
              //      //io.regPc
              //      //RegNextWhen(
              //      //  io.irqIraRegPc.resize(nextIra.getWidth),
              //      //  cond=io.upIsFiring,
              //      //  init=nextIra.getZero
              //      //)
              //      io.irqIraRegPc.last.resize(nextIra.getWidth)
              //    )
              //  } otherwise {
              //    //nextIra := 
              //    nextIra := (
              //      io.irqIraRegPc.head.resize(nextIra.getWidth)
              //    )
              //  }
              //  nextIe/*(0)*/ := False //0x0
              //}
            } else {
              // TODO: *maybe* support more outputs
              //for (idx <- 0 until io.modMemWordValid.size) {
              //  io.modMemWordValid(idx) := !io.gprIsZeroVec(0)(idx)
              //}
            }

            if (opInfo.dstArr.size > 1) {
              if (
                true
                //fullOpInfoIdx.get != cfg.irqJmpOp
              ) {
                //io.modMemWord(0) := (
                //  //io.regPc + ((cfg.instrMainWidth / 8) * 1)
                //  io.regPcPlusInstrSize.resize(
                //    io.modMemWord(0).getWidth
                //  )
                //)
                outp.myEx.wrGprWord(0).payload := (
                  inp.myRegRead.regPcPlusInstrSize.resize(
                    outp.myEx.wrGprWord(0).payload.getWidth
                  )
                )
              }
            } else {
              //io.modMemWordValid.foreach(item => {
              //  item := False
              //})
              outp.myEx.wrGprWord(0).valid := False
            }
            //nextExSetPcValid(enumExSetPcValidOther) := True
            //io.setPc.valid := True
            //io.setPc.dstPc := 0x0
            rTempSetPc.valid := True
            //--------
            opInfo.srcArr(0) match {
              case SrcKind.Gpr => {
                // BEGIN: make sure
                //io.psExSetPc.nextPc := (
                //  io.rdMemWord(io.jmpAddrIdx)
                //)
                // END: make sure
              }
              //case SrcKind.Spr(SprKind.Ira) => {
              //  // BEGIN: make sure
              //  //io.psExSetPc.nextPc := (
              //  //  io.rIra
              //  //)
              //  // END: make sure
              //  require(
              //    opInfo.dstArr.size == 2,
              //    s"not yet implemented: "
              //    + s"opInfo(${opInfo}) index:${opInfoIdx}"
              //  )
              //  if (opInfo.dstArr(1) == DstKind.Ie) {
              //    when (!io.shouldIgnoreInstr(2)) {
              //      nextHadRetIra := True
              //    }
              //  }
              //}
              //case SrcKind.Spr(SprKind.Ids) => {
              //  require(
              //    opInfo.dstArr.size == 3,
              //    s"not yet implemented: "
              //    + s"opInfo(${opInfo}) index:${opInfoIdx}"
              //  )
              //}
              case _ => {
                require(
                  false,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
              }
            }
          }
          case CpyOpKind.Br => {
            if (opInfo.dstArr.size == 1) (
              //io.modMemWordValid.foreach(current => {
              //  current := False
              //})
              outp.myEx.wrGprWord(0).valid := False
            )
            //nextIndexReg := 0x0
            opInfo.cond match {
              case CondKind.Always => {
                //nextExSetPcValid(enumExSetPcValidOther) := True
                rTempSetPc.valid := True
                //myPsExSetPcCmpEq.rValid := (
                //  False
                //  //0x0
                //)
                //myPsExSetPcCmpNe.rValid := (
                //  False
                //  //0x0
                //)
                //io.psExSetPc.valid := RegNext(
                //  next=nextExSetPcValid,
                //  init=False,
                //)

                if (opInfo.dstArr.size > 1) {
                  //io.modMemWord(0) := (
                  //  //io.regPc + ((cfg.instrMainWidth / 8) * 1)
                  //  io.regPcPlusInstrSize.resize(
                  //    io.modMemWord(0).getWidth
                  //  )
                  //)
                  outp.myEx.wrGprWord(0).payload := (
                    inp.myRegRead.regPcPlusInstrSize.resize(
                      outp.myEx.wrGprWord(0).payload.getWidth
                    )
                  )
                }
              }
              case CondKind.Eq => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidOther) := (
                  //  (io.rFlagZ) //init(False)
                  //)
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidOther) := (
                  //  io.rdMemWord(io.brCondIdx(0))
                  //  === io.rdMemWord(io.brCondIdx(1))
                  //)
                  rTempSetPc.valid := (
                    myRdGprWord(brCondIdx(0))
                    === myRdGprWord(brCondIdx(1))
                  )
                }
              }
              case CondKind.Ne => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidOther) := (
                  //  (!io.rFlagZ) //init(False)
                  //)
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidOther) := (
                  //  io.rdMemWord(io.brCondIdx(0))
                  //  =/= io.rdMemWord(io.brCondIdx(1))
                  //)
                  rTempSetPc.valid := (
                    myRdGprWord(brCondIdx(0))
                    =/= myRdGprWord(brCondIdx(1))
                  )
                }
              }
              case CondKind.Mi => {
                //nextExSetPcValid(enumExSetPcValidOther) := (
                //  (io.rFlagN) //init(False)
                //)
                require(
                  false,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
              }
              case CondKind.Pl => {
                //nextExSetPcValid(enumExSetPcValidOther) := (
                //  (!io.rFlagN) //init(False)
                //)
                require(
                  false,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
              }
              case CondKind.Vs => {
                //nextExSetPcValid(enumExSetPcValidOther) := (
                //  (io.rFlagV) //init(False)
                //)
                require(
                  false,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
              }
              case CondKind.Vc => {
                //nextExSetPcValid(enumExSetPcValidOther) := (
                //  (!io.rFlagV) //init(False)
                //)
                require(
                  false,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
              }
              case CondKind.Geu => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  //nextExSetPcValid(enumExSetPcValidCond) := (
                  //  (io.rFlagC)
                  //  //init(False)
                  //)
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidCond) := {
                  //  (
                  //    (
                  //      io.rdMemWord(io.brCondIdx(0))
                  //      >= io.rdMemWord(io.brCondIdx(1))
                  //    )
                  //    //init(False)
                  //  )
                  //}
                  rTempSetPc.valid := {
                    (
                      (
                        myRdGprWord(brCondIdx(0))
                        >= myRdGprWord(brCondIdx(1))
                      )
                      //init(False)
                    )
                  }
                }
              }
              case CondKind.Ltu => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  //nextExSetPcValid(enumExSetPcValidCond) := (
                  //  (!io.rFlagC)
                  //  //init(False)
                  //)
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidCond) := {
                  //  (
                  //    (
                  //      io.rdMemWord(io.brCondIdx(0))
                  //      < io.rdMemWord(io.brCondIdx(1))
                  //    )
                  //    //init(False)
                  //  )
                  //}

                  rTempSetPc.valid := {
                    (
                      (
                        myRdGprWord(brCondIdx(0))
                        < myRdGprWord(brCondIdx(1))
                      )
                      //init(False)
                    )
                  }
                }
              }
              case CondKind.Gtu => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  //nextExSetPcValid(enumExSetPcValidCond) := (
                  //  (io.rFlagC && !io.rFlagZ)
                  //  //init(False)
                  //)
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidCond) := {
                  //  (
                  //    (
                  //      io.rdMemWord(io.brCondIdx(0))
                  //      > io.rdMemWord(io.brCondIdx(1))
                  //    )
                  //  )
                  //}
                  rTempSetPc.valid := {
                    (
                      (
                        myRdGprWord(brCondIdx(0))
                        > myRdGprWord(brCondIdx(1))
                      )
                    )
                  }
                }
              }
              case CondKind.Leu => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  //nextExSetPcValid(enumExSetPcValidCond) := (
                  //  (!io.rFlagC || io.rFlagZ)
                  //  //init(False)
                  //)
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidCond) := {
                  //  (
                  //    (
                  //      io.rdMemWord(io.brCondIdx(0))
                  //      <= io.rdMemWord(io.brCondIdx(1))
                  //    )
                  //  )
                  //}
                  rTempSetPc.valid := {
                    (
                      (
                        myRdGprWord(brCondIdx(0))
                        <= myRdGprWord(brCondIdx(1))
                      )
                    )
                  }
                }
              }
              case CondKind.Ges => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  //nextExSetPcValid(enumExSetPcValidCond) := (
                  //  (!(io.rFlagN ^ io.rFlagV))
                  //  //init(False)
                  //)
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidCond) := {
                  //  (
                  //    (
                  //      io.rdMemWord(io.brCondIdx(0)).asSInt
                  //      >= io.rdMemWord(io.brCondIdx(1)).asSInt
                  //    )
                  //  )
                  //}
                  rTempSetPc.valid := {
                    (
                      (
                        myRdGprWord(brCondIdx(0)).asSInt
                        >= myRdGprWord(brCondIdx(1)).asSInt
                      )
                    )
                  }
                }
              }
              case CondKind.Lts => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  //nextExSetPcValid(enumExSetPcValidCond) := (
                  //  (io.rFlagN ^ io.rFlagV)
                  //  //init(False)
                  //)
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidCond) := {
                  //  (
                  //    (
                  //      io.rdMemWord(io.brCondIdx(0)).asSInt
                  //      < io.rdMemWord(io.brCondIdx(1)).asSInt
                  //    )
                  //  )
                  //}
                  rTempSetPc.valid := {
                    (
                      (
                        myRdGprWord(brCondIdx(0)).asSInt
                        < myRdGprWord(brCondIdx(1)).asSInt
                      )
                    )
                  }
                }
              }
              case CondKind.Gts => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  //nextExSetPcValid(enumExSetPcValidCond) := (
                  //  ((!(io.rFlagN ^ io.rFlagV)) & !io.rFlagZ)
                  //  //init(False)
                  //)
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidCond) := {
                  //  (
                  //    (
                  //      io.rdMemWord(io.brCondIdx(0)).asSInt
                  //      > io.rdMemWord(io.brCondIdx(1)).asSInt
                  //    )
                  //  )
                  //}
                  rTempSetPc.valid := {
                    (
                      myRdGprWord(brCondIdx(0)).asSInt
                      > myRdGprWord(brCondIdx(1)).asSInt
                    )
                  }
                }
              }
              case CondKind.Les => {
                if (
                  opInfo.srcArr(0) == SrcKind.Spr(SprKind.AluFlags)
                  && opInfo.srcArr(1) == SrcKind.Imm()
                ) {
                  //nextExSetPcValid(enumExSetPcValidCond) := (
                  //  ((io.rFlagN ^ io.rFlagV) | io.rFlagZ)
                  //  //init(False)
                  //)
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                } else {
                  require(
                    opInfo.srcArr(0) == SrcKind.Gpr
                    && opInfo.srcArr(1) == SrcKind.Gpr,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //nextExSetPcValid(enumExSetPcValidCond) := {
                  //  (
                  //    (
                  //      io.rdMemWord(io.brCondIdx(0)).asSInt
                  //      <= io.rdMemWord(io.brCondIdx(1)).asSInt
                  //    )
                  //  )
                  //}
                  rTempSetPc.valid := {
                    (
                      (
                        myRdGprWord(brCondIdx(0)).asSInt
                        <= myRdGprWord(brCondIdx(1)).asSInt
                      )
                    )
                  }
                }
              }
              case CondKind.Z => {
                require(
                  opInfo.srcArr(0) == SrcKind.Gpr,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
                //nextExSetPcValid(enumExSetPcValidOther) := (
                //  (io.rdMemWord(io.brCondIdx(0)) === 0)
                //)
                rTempSetPc.valid := (
                  (myRdGprWord(brCondIdx(0)) === 0)
                )
              }
              case CondKind.Nz => {
                require(
                  opInfo.srcArr(0) == SrcKind.Gpr,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
                //nextExSetPcValid(enumExSetPcValidOther) := (
                //  (io.rdMemWord(io.brCondIdx(0)) =/= 0)
                //)
                rTempSetPc.valid := (
                  (myRdGprWord(brCondIdx(0)) =/= 0)
                )
              }
              case _ => {
                require(
                  false,
                  "not yet implemented"
                )
              }
            }
          }
        }
      }
      case OpSelect.Alu => {
        require(
          opInfo.cond == CondKind.Always,
          s"not yet implemented: "
          + s"opInfo(${opInfo}) index:${opInfoIdx}"
        )
        require(
          opInfo.memAccess == MemAccessKind.NoMemAccess,
          s"not yet implemented: "
          + s"opInfo(${opInfo}) index:${opInfoIdx}"
        )
        require(
          opInfo.addrCalc match {
            case AddrCalcKind.AddReduce() => {
              true
            }
            case _ => {
              false
            }
          },
          s"not yet implemented: "
          + s"opInfo(${opInfo}) index:${opInfoIdx}"
        )
        opInfo.aluOp.get match {
          case AluOpKind.Add => {
            val myBinop = AluOpKind.Add.binopFunc(
              cfg=cfg,
              left=selRdInpWord(0),
              right=selRdInpWord(1),
              carry=(
                if (cfg.myHaveAluFlags) {
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //io.rFlagC
                  False
                } else (
                  False
                )
              ),
            )(
              width=cfg.mainWidth
            )
            opInfo.dstArr(0) match {
              case DstKind.Spr(kind) => {
                //kind match {
                //  case SprKind.AluFlags => {
                //    if (opInfo.dstArr.size == 1) {
                //      nextAluFlags := myBinop.main
                //      io.modMemWordValid.foreach(current => {
                //        current := False
                //      })
                //      //io.aluModMemWordValid.foreach(current => {
                //      //  current := False
                //      //})
                //      //io.modMemWord.foreach(modMemWord => {
                //      //  modMemWord := modMemWord.getZero
                //      //})
                //    } else {
                //      nextFlagN := myBinop.flagN
                //      nextFlagV := myBinop.flagV
                //      nextFlagC := myBinop.flagC
                //      nextFlagZ := myBinop.flagZ
                //    }
                //  }
                //  case SprKind.Ids => {
                //    nextIds := myBinop.main
                //    io.modMemWordValid.foreach(current => {
                //      current := False
                //    })
                //    //io.aluModMemWordValid.foreach(current => {
                //    //  current := False
                //    //})
                //    //io.modMemWord.foreach(modMemWord => {
                //    //  modMemWord := modMemWord.getZero
                //    //})
                //  }
                //  case SprKind.Ira => {
                //    nextIra := myBinop.main
                //    io.modMemWordValid.foreach(current => {
                //      current := False
                //    })
                //    //io.aluModMemWordValid.foreach(current => {
                //    //  current := False
                //    //})
                //    //io.modMemWord.foreach(modMemWord => {
                //    //  modMemWord := modMemWord.getZero
                //    //})
                //  }
                //  case SprKind.Ie => {
                //    nextIe := myBinop.main(0)
                //    io.modMemWordValid.foreach(current => {
                //      current := False
                //    })
                //    //io.aluModMemWordValid.foreach(current => {
                //    //  current := False
                //    //})
                //    //io.modMemWord.foreach(modMemWord => {
                //    //  modMemWord := modMemWord.getZero
                //    //})
                //  }
                //  case SprKind.Ity => {
                //    nextIty := myBinop.main
                //    io.modMemWordValid.foreach(current => {
                //      current := False
                //    })
                //    //io.aluModMemWordValid.foreach(current => {
                //    //  current := False
                //    //})
                //    //io.modMemWord.foreach(modMemWord => {
                //    //  modMemWord := modMemWord.getZero
                //    //})
                //  }
                //  case SprKind.Sty => {
                //    nextSty := myBinop.main
                //    io.modMemWordValid.foreach(current => {
                //      current := False
                //    })
                //    //io.aluModMemWordValid.foreach(current => {
                //    //  current := False
                //    //})
                //    //io.modMemWord.foreach(modMemWord => {
                //    //  modMemWord := modMemWord.getZero
                //    //})
                //  }
                //  case SprKind.Hi => {
                //    nextHi := myBinop.main
                //    io.modMemWordValid.foreach(current => {
                //      current := False
                //    })
                //    //io.aluModMemWordValid.foreach(current => {
                //    //  current := False
                //    //})
                //    //io.modMemWord.foreach(modMemWord => {
                //    //  modMemWord := modMemWord.getZero
                //    //})
                //  }
                //  case SprKind.Lo => {
                //    nextLo := myBinop.main
                //    io.modMemWordValid.foreach(current => {
                //      current := False
                //    })
                //    //io.aluModMemWordValid.foreach(current => {
                //    //  current := False
                //    //})
                //    //io.modMemWord.foreach(modMemWord => {
                //    //  modMemWord := modMemWord.getZero
                //    //})
                //  }
                //  case _ => {
                //    require(
                //      false,
                //      s"not yet implemented: ${kind}"
                //    )
                //  }
                //}
                require(
                  false,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
              }
              case DstKind.HiddenReg(HiddenRegKind.IndexReg) => {
                //io.modMemWordValid.foreach(current => {
                //  current := False
                //})
                require(
                  false,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
              }
              case _ => {
                //nextIndexReg := 0x0
              }
            }
            outp.myEx.wrGprWord(0).payload := (
              if (
                opInfo.dstArr.find(_ == DstKind.Gpr) != None
              ) {
                myBinop.main
              } else {
                selRdInpWord(0).getZero
              }
            )
          }
          case AluOpKind.Sub => {
            val myBinop = AluOpKind.Sub.binopFunc(
              cfg=cfg,
              left=selRdInpWord(0),
              right=selRdInpWord(1),
              carry=(
                if (cfg.myHaveAluFlags) {
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //io.rFlagC
                  False
                } else (
                  False
                )
              ),
            )(
              width=cfg.mainWidth
            )
            if (opInfo.dstArr(0) == DstKind.Spr(SprKind.AluFlags)) {
              //nextFlagN := myBinop.flagN
              //nextFlagV := myBinop.flagV
              //nextFlagC := myBinop.flagC
              //nextFlagZ := myBinop.flagZ
              require(
                false,
                s"not yet implemented: "
                + s"opInfo(${opInfo}) index:${opInfoIdx}"
              )
            }
            outp.myEx.wrGprWord(0).payload := (
              if (
                opInfo.dstArr.find(_ == DstKind.Gpr) != None
              ) {
                myBinop.main
              } else {
                selRdInpWord(0).getZero
              }
            )
            //nextIndexReg := 0x0
          }
          case AluOpKind.LcvAlu(aluOp) => {
            require(
              false,
              s"not yet implemented: "
              + s"opInfo(${opInfo}) index:${opInfoIdx}"
            )
          }
          case op => {
            val binop = op.binopFunc(
              cfg=cfg,
              left=selRdInpWord(0),
              right=selRdInpWord(1),
              carry=(
                if (cfg.myHaveAluFlags) {
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //io.rFlagC
                  False
                } else (
                  False
                )
              ),
            )(
              // TODO: support more widths than just
              // `cfg.mainWidth`
              width=cfg.mainWidth
            )
            if (opInfo.dstArr(0) == DstKind.Spr(SprKind.AluFlags)) {
              require(
                false,
                s"not yet implemented: "
                + s"opInfo(${opInfo}) index:${opInfoIdx}"
              )
              //nextFlagN := binop.flagN
              //nextFlagV := binop.flagV
              //nextFlagC := binop.flagC
              //nextFlagZ := binop.flagZ
            }
            outp.myEx.wrGprWord(0).payload := binop.main
            //nextIndexReg := 0x0
          }
        }
      }
      case OpSelect.AluShift => {
        //io.opIsAluShift := True
        //io.modMemWord.foreach(item => {
        //  item := 0x0
        //})
        //io.aluModMemWordValid.foreach(_ := False)
        //io.aluOp := LcvAluDel1InpOpEnum.ZERO
        require(
          opInfo.cond == CondKind.Always,
          s"not yet implemented: "
          + s"opInfo(${opInfo}) index:${opInfoIdx}"
        )
        require(
          opInfo.memAccess == MemAccessKind.NoMemAccess,
          s"not yet implemented: "
          + s"opInfo(${opInfo}) index:${opInfoIdx}"
        )
        require(
          opInfo.addrCalc match {
            case AddrCalcKind.AddReduce() => {
              true
            }
            case _ => {
              false
            }
          },
          s"not yet implemented: "
          + s"opInfo(${opInfo}) index:${opInfoIdx}"
        )
        opInfo.aluShiftOp.get match {
          case op => {
            val binop = op.binopFunc(
              cfg=cfg,
              left=selRdInpWord(0),
              right=selRdInpWord(1),
              carry=(
                if (cfg.myHaveAluFlags) {
                  require(
                    false,
                    s"not yet implemented: "
                    + s"opInfo(${opInfo}) index:${opInfoIdx}"
                  )
                  //io.rFlagC
                  False
                } else (
                  False
                )
              ),
            )(
              // TODO: support more widths than just
              // `cfg.mainWidth`
              width=cfg.mainWidth
            )
            if (opInfo.dstArr(0) == DstKind.Spr(SprKind.AluFlags)) {
                require(
                  false,
                  s"not yet implemented: "
                  + s"opInfo(${opInfo}) index:${opInfoIdx}"
                )
              //nextFlagN := binop.flagN
              //nextFlagV := binop.flagV
              //nextFlagC := binop.flagC
              //nextFlagZ := binop.flagZ
            }
            outp.myEx.wrGprWord(0).payload := binop.main
          }
        }
      }
      case OpSelect.MultiCycle => {
      }
    }
  }

  switch (
    myFullHaveInstrCondUp
    ## inp.myId.splitOp.cpyCpyuiAluNonShiftOp
  ) {
    for (
      ((_, opInfo), idx)
      <- cfg.cpyCpyuiAluNonShiftOpInfoMap.view.zipWithIndex
    ) {
      is (
        (1 << outp.myId.splitOp.cpyCpyuiAluNonShiftOp.getWidth)
        | idx
      ) {
        setWrOutpWordMain(
          opInfo=opInfo,
          opInfoIdx=idx,
        )
        //io.shiftModMemWord := 0x0
      }
    }
    default {
    }
  }
  switch (
    myFullHaveInstrCondUp
    ## inp.myId.splitOp.jmpBrAlwaysEqNeOp
  ) {
    for (
      ((fullOpInfoIdx, opInfo), idx)
      <- cfg.jmpBrAlwaysEqNeOpInfoMap.view.zipWithIndex
    ) {
      is (idx) {
        setWrOutpWordMain(
          opInfo=opInfo,
          opInfoIdx=idx,
          //fullOpInfoIdx=Some(fullOpInfoIdx),
        )
        //io.shiftModMemWord := 0x0
      }
    }
    default {
    }
  }

// >>> for idx in range(size):
// ...     print(idx, ("-" * (size - idx - 1) + "1" + ("0" * idx)))
// ...     
// 0 ---1
// 1 --10
// 2 -100
// 3 1000
  switch (
    myFullHaveInstrCondUp
    ## inp.myId.splitOp.jmpBrOtherOp
  ) {
    for (
      ((fullOpInfoIdx, opInfo), idx)
      <- cfg.jmpBrOtherOpInfoMap.view.zipWithIndex
    ) {
      val size = cfg.jmpBrOtherOpInfoMap.size
      is (
        //idx
        MaskedLiteral(
          "1"
          + ("-" * (size - idx - 1) + "1" + ("0" * idx))
        )
      ) {
        setWrOutpWordMain(
          opInfo=opInfo,
          opInfoIdx=idx,
          //fullOpInfoIdx=Some(fullOpInfoIdx),
        )
        //io.shiftModMemWord := 0x0
      }
    }
    default {
    }
  }

  io.myDbusH2dPushStm.valid := (
    myFullHaveInstrCondDown
    && outp.myId.splitOp.opIsMemAccess
  )
  io.myDbusH2dPushStm.byteSize := myDbusHostPayload.myLcvDbusByteSize
  io.myDbusH2dPushStm.src.allowOverride
  io.myDbusH2dPushStm.src := (
    (
      RegNextWhen(
        io.myDbusH2dPushStm.src.asSInt + 1,
        cond=io.myDbusH2dPushStm.fire,
        //init=io.myDbusH2dPushStm.src.getZero,
      )
      init(-1)
    ).asUInt
  )
  io.myDbusH2dPushStm.addr := myDbusHostPayload.addr
  io.myDbusH2dPushStm.data := myDbusHostPayload.data
  io.myDbusH2dPushStm.isWrite := myDbusHostPayload.accKind.asBits(1)

  if (
    io.multiCycleH2dBusVec != null
    && io.multiCycleH2dBusVec.size > 0
  ) {
    io.multiCycleH2dBusVec.zipWithIndex.foreach{
      case (item, idx) => {
        item.valid := (
          myFullHaveInstrCondDown
          && outp.myId.splitOp.opIsMultiCycle
          && (outp.myId.splitOp.multiCycleOpGroup === idx)
        )

        if (outp.myId.splitOp.multiCycleOpKind != null) {
          for (jdx <- 0 until item.srcVec.size) {
            item.srcVec(jdx) := 0x0

            switch (
              outp.myId.splitOp.multiCycleOpKind
            ) {
              for (
                ((group, innerMap), groupIdx)
                <- cfg.multiCycleOpInfoMap.view.zipWithIndex
              ) {
                if (groupIdx == idx) {
                  for (
                    ((_, opInfo), kindIdx) <- innerMap.view.zipWithIndex
                  ) {
                    is (kindIdx) {
                      item.srcVec(jdx) := (
                        mySelRdInpWord(
                          opInfo=opInfo,
                          idx=jdx,
                        )
                      )
                    }
                  }
                }
              }
              default {
              }
            }
          }
        }

        if (item.kind != null) {
          item.kind := outp.myId.splitOp.multiCycleOpKind
        }
      }
    }
  }

  myBubbleCond := (
    if (
      io.multiCycleH2dBusVec != null
      && io.multiCycleH2dBusVec.size > 0
    ) (
      LcvOrR(
        io.myDbusH2dPushStm.isStall
        ## Vec(io.multiCycleH2dBusVec.map{_.isStall})
      )
    ) else (
      io.myDbusH2dPushStm.isStall
    )
  )

  //when (io.setPc.fire) {
  //  myShouldIgnoreInstr := True
  //}

  //when (
  //  up.isValid
  //  && myTempDownIsReady
  //  && RegNext(myShouldIgnoreInstr, init=False)
  //  && inp.myIf.regPcSetItCnt.lsb
  //) {
  //  myShouldIgnoreInstr := False
  //}
  //--------
  cLink.duplicateWhen(myBubbleCond)

  //down(pOutp) := outp
  down(pOutp).bubble.allowOverride
  when (myBubbleCond) {
    down(pOutp).bubble := True//myBubbleCond
  }

  //--------
  case class MyFwdInfo(
  ) extends Bundle {
    val data = UInt(cfg.mainWidth bits)
  }

  val myHistFwdInfo = {
    val temp = MyFwdInfo()
    temp.data := outp.myEx.wrGprWord(0).payload
    History(
      that=temp,
      when=(
        // TODO: this may need to be reworked for register renaming?
        //myFullHaveInstrCondMost
        //&& up.isReady
        myFullHaveInstrCondUp
      ),
      length=(
        cfg.optForFmaxPsExFwdSize
      ),
      init=temp.getZero,
    )
  }

  for (jdx <- 0 until myRdGprWord.size) {
    switch (
      inp.myRegRead.rdGprFwdIdx(jdx)
    ) {
      for (idx <- 0 until myHistFwdInfo.size) {
        if (idx == 0) {
          myRdGprWord(jdx) := inp.myRegRead.rdGprWord(jdx)
        } else { // if (idx > 0)
          myRdGprWord(jdx) := myHistFwdInfo(idx).data
        }
      }
    }
  }
  //--------
  //val rPrevExSetNextPcKind = (
  //  RegInit(
  //    Flow(
  //      cloneOf(inp.myId.splitOp.exSetNextPcKind)
  //    ).getZero
  //  )
  //)

  switch (
    myFullHaveInstrCondUp
    ## inp.myId.splitOp.exSetNextPcKind
  ) {
    is (
      (1 << inp.myId.splitOp.exSetNextPcKind.getBitsWidth)
      | SnowHousePsExSetNextPcKind.Dont.position
    ) {
    }
    is (
      (1 << inp.myId.splitOp.exSetNextPcKind.getBitsWidth)
      | SnowHousePsExSetNextPcKind.PcPlusImm.position
    ) {
      def myDstPcRange = (
        rTempSetPc.dstPc.high
        downto log2Up(cfg.instrSizeBytes)
      )
      rTempSetPc.dstPc := 0x0
      rTempSetPc.dstPc(myDstPcRange) := (
        (
          if (cfg.optShiftRegPcImmAddend) (
            inp.myRegRead.regPcPlusInstrSize(myDstPcRange)
            + (
              inp.myId.imm.last //- cfg.instrSizeBytes
            )
          ) else (
            inp.myIf.myRegPcVec(3)(myDstPcRange)
              + inp.myId.imm.last(
                inp.myId.imm.last.high
                downto log2Up(cfg.instrSizeBytes)
              )
              //- 1 // RISC-V stuff here
          )
        ).resize(
          rTempSetPc.dstPc(
            myDstPcRange
          ).getWidth
        )//,
      )
    }
    is (
      (1 << inp.myId.splitOp.exSetNextPcKind.getBitsWidth)
      | SnowHousePsExSetNextPcKind.RdMemWord.position
    ) {
      rTempSetPc.dstPc := (
        myRdGprWord(jmpAddrIdx)(
          cfg.mainAddrWidth - 1 downto 0
        )
      )
    }
    is (
      (1 << inp.myId.splitOp.exSetNextPcKind.getBitsWidth)
      | SnowHousePsExSetNextPcKind.RdMemWordPlusImm.position
    ) {
      rTempSetPc.dstPc := (
        (
          if (cfg.optShiftRegPcImmAddend)(
            myRdGprWord(jmpAddrIdx)(
              cfg.mainAddrWidth - 1
              downto log2Up(cfg.instrSizeBytes)
            )
            + (
              inp.myId.imm.last
              //- cfg.instrSizeBytes
            )
          ) else (
            myRdGprWord(jmpAddrIdx)(
              cfg.mainAddrWidth - 1 downto 0
            )
            + (
              inp.myId.imm.last
              //- cfg.instrSizeBytes
            )
          )
        )(
          rTempSetPc.dstPc.bitsRange
        )
      )
    }
    is (
      (1 << inp.myId.splitOp.exSetNextPcKind.getBitsWidth)
      | SnowHousePsExSetNextPcKind.Ira.position
    ) {
      // not yet implemented
    }
    is (
      (1 << inp.myId.splitOp.exSetNextPcKind.getBitsWidth)
      | SnowHousePsExSetNextPcKind.Ids.position
    ) {
      // not yet implemented
    }
  }

  val rPrevInstrWasJmpBr = (
    RegNextWhen(
      (
        inp.myId.splitOp.exSetNextPcKind
        =/= SnowHousePsExSetNextPcKind.Dont
      ),
      cond=myFullHaveInstrCondUp,
      init=False
    )
  )
  val rPrevRegPc = (
    RegNextWhen(
      inp.myIf.myRegPcVec(1),
      cond=myFullHaveInstrCondUp,
      init=inp.myRegRead.regPcPlusInstrSize.getZero
    )
  )
  val rPrevRegPcPlusInstrSize = (
    RegNextWhen(
      inp.myRegRead.regPcPlusInstrSize,
      cond=myFullHaveInstrCondUp,
      init=inp.myRegRead.regPcPlusInstrSize.getZero
    )
  )

  switch (
    (
      myFullHaveInstrCondPartial
      && rPrevInstrWasJmpBr
    )
    ## rTempSetPc.fire
    ## (
      // branch misprediction: assumed taken, but it was *NOT*!
      //rTempSetPc.fire
      //&&
      (
        inp.myIf.myRegPcVec.head
        =/= rTempSetPc.dstPc
      )
    )
    ## (
      // branch misprediction: assumed not taken, but it was!
      //!rTempSetPc.fire
      //&& 
      (
        inp.myIf.myRegPcVec.last
        =/= rPrevRegPcPlusInstrSize
      )
    )
  ) {
    is (M"111-") {
      // branch misprediction: we assumed taken, but it wasn't!
      io.setPc.valid := True
      io.setPc.dstPc := rTempSetPc.dstPc
      myShouldIgnoreInstr := True
    }
    is (M"10-1") {
      // branch misprediction: we assumed *NOT* taken, but it was!
      io.setPc.valid := True
      io.setPc.dstPc := rPrevRegPcPlusInstrSize
      myShouldIgnoreInstr := True
    }
    default {
    }
  }

  when (
    up.isValid
    && myTempDownIsReady
    && RegNext(myShouldIgnoreInstr, init=False)
    && inp.myIf.regPcSetItCnt.lsb
  ) {
    myShouldIgnoreInstr := False
  }
  //--------
  cLink.up.driveFrom(io.up)(
    con=(node, myUpInp) => {
      node(pInp) := myUpInp
    }
  )

  s2mLink.down.driveTo(io.down)(
    con=(myDownOutp, node) => {
      myDownOutp := node(pOutp)
    }
  )

  Builder(linkArr)
  //--------
}

//case class SnowHouseForIpcPipeStageBase(
//  cfg: SnowHouseConfig
//) extends Component {
//  //--------
//  require(
//    cfg.optForIpc
//  )
//  require(
//    cfg.havePsWbMultiCycleStall
//  )
//  //--------
//  val io = SnowHouseForIpcPipeStageBaseIo(cfg=cfg)
//  //--------
//  val linkArr = PipeHelper.mkLinkArr()
//  val pInp = Payload(cloneOf(io.up.payload))
//  val pOutp = Payload(cloneOf(io.down.payload))
//  val cLink = CtrlLink()
//  val sLink = StageLink(
//    up=cLink.down,
//    down={
//      val temp = Node()
//      temp.setName("sLink_down")
//      temp
//    }
//  )
//  val s2mLink = S2MLink(
//    up=sLink.down,
//    down={
//      val temp = Node()
//      temp.setName("s2mLink_down")
//      temp
//    }
//  )
//  linkArr += cLink
//  linkArr += sLink
//  linkArr += s2mLink
//  //--------
//  def up = cLink.up
//  def down = cLink.down
//  //--------
//  val inp = cloneOf(io.up.payload)
//  val outp = cloneOf(io.down.payload)
//  inp := RegNext(inp, init=inp.getZero)
//
//  outp := RegNext(outp, init=outp.getZero)
//
//  when (
//    up.isValid
//  ) {
//    inp := up(pInp)
//    outp.assignSharedFields(inp)
//  }
//  //--------
//  cLink.up.driveFrom(io.up)(
//    con=(node, myUpInp) => {
//      node(pInp) := myUpInp
//    }
//  )
//
//  s2mLink.down.driveTo(io.down)(
//    con=(myDownOutp, node) => {
//      myDownOutp := node(pOutp)
//    }
//  )
//
//  Builder(linkArr)
//  //--------
//}

//case class SnowHouseForIpcPipeStageBase(
//  cfg: SnowHouseConfig
//) extends Component {
//  //--------
//  require(
//    cfg.optForIpc
//  )
//  //--------
//  val io = SnowHouseForIpcPipeStageBaseIo(cfg=cfg)
//  //--------
//  val linkArr = PipeHelper.mkLinkArr()
//  val pInp = Payload(cloneOf(io.up.payload))
//  val pOutp = Payload(cloneOf(io.down.payload))
//  val cLink = CtrlLink()
//  val sLink = StageLink(
//    up=cLink.down,
//    down={
//      val temp = Node()
//      temp.setName("sLink_down")
//      temp
//    }
//  )
//  val s2mLink = S2MLink(
//    up=sLink.down,
//    down={
//      val temp = Node()
//      temp.setName("s2mLink_down")
//      temp
//    }
//  )
//  linkArr += cLink
//  linkArr += sLink
//  linkArr += s2mLink
//  //--------
//  def up = cLink.up
//  def down = cLink.down
//  //--------
//  val inp = cloneOf(io.up.payload)
//  val outp = cloneOf(io.down.payload)
//  inp := RegNext(inp, init=inp.getZero)
//
//  outp := RegNext(outp, init=outp.getZero)
//
//  when (
//    up.isValid
//  ) {
//    inp := up(pInp)
//    outp.assignSharedFields(inp)
//  }
//  //--------
//  cLink.up.driveFrom(io.up)(
//    con=(node, myUpInp) => {
//      node(pInp) := myUpInp
//    }
//  )
//
//  s2mLink.down.driveTo(io.down)(
//    con=(myDownOutp, node) => {
//      myDownOutp := node(pOutp)
//    }
//  )
//
//  Builder(linkArr)
//  //--------
//}


//case class SnowHouseForIpcPipeStageInstrFetch(
//  cfg: SnowHouseConfig,
//) extends Component {
//  //--------
//  require(
//    cfg.optForIpc
//  )
//  require(
//    cfg.haveBranchPredictor
//  )
//  //--------
//  val io = SnowHouseForIpcPipeStageInstrFetchIo(cfg=cfg)
//  //--------
//  val myH2dPushStm = (
//    cloneOf(io.lcvIbus.h2dBus)
//  )
//  myH2dPushStm.addr := (
//    RegNext(
//      myH2dPushStm.addr,
//      init=myH2dPushStm.addr.getZero
//    )
//  )
//  myH2dPushStm.byteSize := log2Up(cfg.instrMainWidth / 8)
//  myH2dPushStm.isWrite := False
//  myH2dPushStm.data := 0x0
//
//  val nextSrc = cloneOf(myH2dPushStm.src)
//  val rSrc = (
//    RegNext(
//      nextSrc.asSInt,
//      //init=nextSrc.getZero,
//    )
//    init(-2)
//  )
//  val tempSrcRnw = (
//    RegNextWhen(
//      next=rSrc,
//      cond=myH2dPushStm.fire,
//    )
//    init(-2)
//  )
//  nextSrc := rSrc.asUInt
//  myH2dPushStm.src := rSrc.asUInt
//  when (myH2dPushStm.fire) {
//    nextSrc := rSrc.asUInt + 1
//  } otherwise {
//    myH2dPushStm.src := tempSrcRnw.asUInt
//  }
//  //--------
//  val myReadyIshCond = Bool()
//  val myReadyIshCondShared = (
//    myH2dPushStm.fire
//  )
//  myReadyIshCond := (
//    myReadyIshCondShared
//  )
//  //--------
//  val myRegPcSetItCnt = (
//    UInt(cfg.myPsIfRegPcSetItCntWidth bits)
//  )
//  val rPrevRegPcSetItCnt = {
//    val temp = (
//      RegNextWhen(
//        next=myRegPcSetItCnt,
//        cond=myReadyIshCond,
//      )
//      init(0x0)
//    )
//    temp
//  }
//  myRegPcSetItCnt.allowOverride
//  myRegPcSetItCnt := rPrevRegPcSetItCnt
//
//  case class MyIbusTempPayload(
//    hasInstr: Boolean,
//  ) extends Bundle {
//    val instr = (
//      hasInstr
//    ) generate (
//      UInt(cfg.instrMainWidth bits)
//    )
//
//    val psIfRegPcSetItCnt = (
//      cloneOf(myRegPcSetItCnt)
//    )
//
//    val myIbusRegPcInfo = (
//      MyIbusRegPcInfo(cfg=cfg)
//    )
//  }
//
//  def myIbusTempRamDepth = (
//    //1 << (cfg.subCfg.myLcvBusSrcWidth + 2)
//    1 << cfg.subCfg.myLcvBusSrcWidth
//    //128
//    //8
//  )
//
//  val myIbusTempRamEtc = {
//    val depth = myIbusTempRamDepth
//    StreamFifo(
//      dataType=MyIbusTempPayload(hasInstr=false),
//      depth=depth,
//      latency=(
//        //2
//        0
//        //1
//      ),
//      forFMax=true,
//    )
//  }
//
//  val rIbusTempRamInitCnt = {
//    val temp = Reg(UInt((cfg.subCfg.myLcvBusSrcWidth + 2) bits))
//    temp.init(temp.getZero)
//    temp
//  }
//
//  // NOTE:
//  // setting `myH2dPushStm.valid` to a constant `True` can cause issues
//  // if the `libsnowhouse` implementation of a CPU is hooked up a
//  // non-pipelined `LcvBus` instruction source
//  // (such as FL4SHK's own `LcvBusMemSlowUnlessBurst` module)
//  myH2dPushStm.valid := False
//  val rSeenFirstBusH2dFire = Reg(Bool(), init=False)
//  when (
//    RegNext(
//      True,
//      init=False
//    )
//  ) {
//    myH2dPushStm.valid := True
//  }
//
//  val myIbusRegPcInfo = MyIbusRegPcInfo(cfg=cfg)
//  //val myD2hPopStm = lcvIbus.d2hBus
//  val myIbusTempFifo = (
//    StreamFifo(
//      dataType=cloneOf(io.lcvIbus.d2hBus.payload),
//      depth=myIbusTempRamDepth,
//      latency=(
//        //2
//        0
//        //1
//      ),
//      forFMax=true,
//    )
//  )
//  def myD2hPopStm = myIbusTempFifo.io.pop
//  myIbusTempFifo.io.push << io.lcvIbus.d2hBus
//
//  val myIbusTempFork = StreamFork(
//    input=myH2dPushStm,
//    portCount=2,
//    synchronous=true,
//  )
//
//  val myIbusTempJoin = StreamJoin(
//    myD2hPopStm,
//    myIbusTempRamEtc.io.pop
//  )
//  myIbusTempJoin.translateInto(
//    io.down
//  )(
//    dataAssignment=(outp, inp) => {
//    }
//  )
//
//  myIbusTempFork.head.translateInto(
//    myIbusTempRamEtc.io.push
//  )(
//    dataAssignment=(outp, inp) => {
//      outp.psIfRegPcSetItCnt := (
//        myRegPcSetItCnt
//      )
//      outp.myIbusRegPcInfo := (
//        myIbusRegPcInfo
//      )
//    }
//  )
//  //--------
//  io.lcvIbus.h2dBus << myIbusTempFork.last
//  //--------
//  val stickySetPc = {
//    val temp = (
//      Flow(SnowHouseForIpcSetPcPayload(cfg=cfg))
//    )
//    //temp.foreach(item => {
//    //  item := RegNext(item, init=item.getZero)
//    //})
//    temp := RegNext(temp, init=temp.getZero)
//    temp.setName(s"psIf_stickySetPc")
//  }
//
//  //val branchTgtBuf = (
//  //  cfg.haveBranchPredictor
//  //) generate (
//  //  SnowHouseForIpcBranchPredictor(cfg=cfg)
//  //  //SnowHouseBranchTgtBufSingle(cfg=cfg)
//  //)
//  //if (cfg.haveBranchPredictor) {
//  //  branchTgtBuf.io.psExSetPc := psExSetPc
//  //  branchTgtBuf.io.upIsFiring := up.isFiring
//  //  branchTgtBuf.io.upIsReady := myReadyIshCond //myUpdatePcCond
//  //}
//
//  val takeJumpCntMaxVal = cfg.takeJumpCntMaxVal
//  val rTakeJumpCnt = {
//    val temp = Reg(Flow(UInt(
//      log2Up(takeJumpCntMaxVal + 1) + 1 bits
//    )))
//    temp.init(temp.getZero)
//    temp
//  }
//
//  when (rTakeJumpCnt.fire) {
//    stickySetPc.valid := False
//  }
//
//  when (io.setPc.valid) {
//    //stickySetPc.foreach(_.valid := True)
//    //stickySetPc(0).btbElemWithBrKind.allowOverride
//    //stickySetPc(0).btbElemWithBrKind := io.setPc.btbElemWithBrKind
//    //stickySetPc(0).nextPc.allowOverride
//    //stickySetPc(0).nextPc := io.setPc.nextPc
//
//    stickySetPc.valid := True
//    stickySetPc.payload := io.setPc.payload
//  }
//  //--------
//}
