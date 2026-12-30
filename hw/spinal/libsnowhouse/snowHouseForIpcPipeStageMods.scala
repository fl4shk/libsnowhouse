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
  case object PreFwdAndRegClaim extends MyForIpcPipeStageKind {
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
    //_haveInstrFetch
    true
  ) generate (
    Vec.fill(cfg.lowerMyFanoutRegPc)(
      UInt(cfg.mainAddrWidth bits)
    )
  )
  val myIbusSrc = (
    //_haveInstrFetch
    true
  ) generate (
    UInt(cfg.subCfg.lcvIbusEtcCfg.loBusCfg.srcWidth bits)
  )
  val regPcSetItCnt = (
    //_haveInstrFetch
    true
  ) generate (
    UInt(cfg.myPsIfRegPcSetItCntWidth bits)
  )
}

case class SnowHouseForIpcInstrDecodePayload(
  cfg: SnowHouseConfig
) extends Bundle {
  //--------
  //val regPcSetItCnt = (
  //  //_haveInstrDecode
  //  true
  //) generate (
  //  Vec.fill(cfg.lowerMyFanoutMain)(
  //    UInt(
  //      //cfg.instrCntWidth bits
  //      //2 bits
  //      cfg.regPcSetItCntWidth bits
  //    )
  //  )
  //)
  //--------
  //val splitOp = (
  //  //_haveInstrDecode
  //  true
  //) generate (
  //  SnowHouseForIpcSplitOp(cfg=cfg)
  //)

  val op = (
    //_haveInstrDecode
    true
  ) generate (
    // TODO: *maybe* support a new `splitOp` impl?
    Flow(UInt(log2Up(cfg.opInfoMap.size) bits))
  )
  //--------
  val imm = (
    //_haveInstrDecode
    true
  ) generate (
    Vec.fill(cfg.lowerMyFanoutMain)(
      UInt(cfg.mainWidth bits)
    )
  )
  //--------
  //val encInstr = (
  //  //_haveInstrDecode
  //  true
  //) generate (
  //  Vec.fill(cfg.optMaxNumWrGprs)(
  //    UInt(cfg.instrMainWidth bits)
  //  )
  //)
  //--------
  val rdGprIdxVec = (
    //_haveInstrDecode
    true
  ) generate (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(log2Up(cfg.numGprs) bits)
    )
  )
  val wrGprIdxVec = (
    //_haveInstrDecode
    true
  ) generate (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(log2Up(cfg.numGprs) bits)
    )
  )
  //--------
  val rdGprIsZeroVec = (
    //_haveInstrDecode
    true
  ) generate (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      //UInt(log2Up(cfg.numGprs) bits)
      Bool()
    )
  )
  val wrGprIsZeroVec = (
    //_haveInstrDecode
    true
  ) generate (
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
    //_haveRegRename
    true
  ) generate (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(log2Up(cfg.numRenamedGprs) bits)
    )
  )

  val wrRenamedGprIdxVec = (
    //_haveRegRename
    true
  ) generate (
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
case class SnowHouseForIpcPreFwdAndRegClaimPayload(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  val regPcPlus1Instr = (
    //_havePreFwdAndRegClaim
    true
  ) generate (
    UInt(
      //cfg.mainWidth bits
      cfg.mainAddrWidth bits
    )
  )
  val regPcPlusInstrSize = (
    //_havePreFwdAndRegClaim
    true
  ) generate (
    UInt(
      //cfg.mainWidth bits
      cfg.mainAddrWidth bits
    )
  )
  val regPcPlusImm = (
    //_havePreFwdAndRegClaim
    true
  ) generate (
    UInt(
      //cfg.mainWidth bits
      cfg.mainAddrWidth bits
    )
  )
  //--------
  val rdGprFwdIdx = (
    //_havePreFwdAndRegClaim
    true
  ) generate (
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
    //_haveExecute
    true
  ) generate (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(cfg.mainWidth bits)
    )
  )
  val wrGprWord = (
    //_haveExecute
    true
  ) generate (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(cfg.mainWidth bits)
    )
  )
  //--------
  val myDbusSrc = (
    //_haveExecute
    true
  ) generate (
    UInt(cfg.subCfg.lcvDbusEtcCfg.loBusCfg.srcWidth bits)
  )
  //--------
}

case class SnowHouseForIpcWriteBackPayload(
  cfg: SnowHouseConfig,
) extends Bundle {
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
  private[libsnowhouse] val _havePreFwdAndRegClaim = (
    (mask & MyForIpcPipeStageKind.PreFwdAndRegClaim.flag) != 0.toLong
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
  val myRr = (
    _haveRegRename
  ) generate (
    SnowHouseForIpcRegRenamePayload(cfg=cfg)
  )
  //--------
  // OooIssue
  val myOi = (
    _haveOooIssue
  ) generate (
    SnowHouseForIpcOooIssuePayload(cfg=cfg)
  )
  //--------
  // PreFwdAndRegClaim
  val myPfrc = (
    _havePreFwdAndRegClaim
  ) generate (
    SnowHouseForIpcPreFwdAndRegClaimPayload(cfg=cfg)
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
    Vec.fill(cfg.optForIpcIfUntilIdNumStages)(
      cloneOf(io.down)
    )
  )

  for (idx <- 1 until myDownStmVec.size) {
    if (idx + 1 < myDownStmVec.size) {
      myDownStmVec(idx) <-/< myDownStmVec(idx - 1)
    } else {
      io.down << myDownStmVec(idx)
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
  val myDownStm = cloneOf(io.down)
  io.down <-/< myDownStm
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
  val myInstr = UInt(cfg.instrMainWidth bits)

  // TODO: *maybe* the `.throwWhen(...)` is unnecessary?
  myTempJoin.throwWhen(
    myTempJoin._1.myIf.myIbusSrc =/= myTempJoin._2.src
  ).translateInto(myDownStm)(
    dataAssignment=(myDownOutp, myJoinInp) => {
      outp.myIf := myJoinInp._1.myIf
      myInstr := myJoinInp._2.data
      myDownOutp := outp
    }
  )
  val myDecodeArea = (
    cfg.doForIpcInstrDecodeFunc(this)
  )
  //--------
}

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
